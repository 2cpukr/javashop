package com.javaboard.shop.service;

import com.javaboard.shop.service.pay.ShopCardPayments;
import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.domain.ShopOrder;
import com.javaboard.shop.domain.ShopOrderItem;
import com.javaboard.shop.domain.OrderEventKind;
import com.javaboard.shop.domain.ShopShipment;
import com.javaboard.shop.dto.AdminOrderRow;
import com.javaboard.shop.dto.AdminOrderView;
import com.javaboard.shop.dto.Delivery;
import com.javaboard.shop.dto.OrderFilter;
import com.javaboard.shop.dto.OrderView;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.repository.ShopShipmentRepository;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orders for the shop's administrators: the list (depositor's name only), the dialog with the recipient (audited), a
 * step on (입금 확인 and on) and cancelling. Every change is audited in its own transaction.
 */
@Service
@Transactional
public class ShopOrderAdmin {

    public static final int PAGE_SIZE = 30;

    private final ShopOrderRepository orders;
    private final ShopOrderItemRepository orderItems;
    private final ShopShipmentRepository shipments;
    private final ShopOrders shopOrders;
    private final ShopOrderEvents events;
    private final AuditRecorder audit;
    private final ShopReturnRecords returns;
    private final ShopCardPayments cards;

    public ShopOrderAdmin(ShopOrderRepository orders, ShopOrderItemRepository orderItems,
                          ShopShipmentRepository shipments, ShopOrders shopOrders, ShopOrderEvents events,
                          AuditRecorder audit, ShopReturnRecords returns, ShopCardPayments cards) {
        this.returns = returns;
        this.cards = cards;
        this.orders = orders;
        this.orderItems = orderItems;
        this.shipments = shipments;
        this.shopOrders = shopOrders;
        this.events = events;
        this.audit = audit;
    }

    /** One page (1-based) of orders by the list's filters, each with how it is being sent. */
    @Transactional(readOnly = true)
    public Page<AdminOrderRow> list(OrderFilter filter, ZoneId zone, int page) {
        var from = filter.from() == null ? null : filter.from().atStartOfDay(zone).toInstant();
        var until = filter.to() == null ? null : filter.to().plusDays(1).atStartOfDay(zone).toInstant();
        var found = orders.findForAdmin(filter.status(), from, until, filter.search("depositor"),
                filter.search("recipient"), filter.like("invoice"), filter.carrier(), filter.like("product"),
                filter.partial(), filter.receiptPending(), filter.returnsOpen(), PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE));
        if (found.isEmpty()) {
            return found.map(order -> new AdminOrderRow(new OrderView(order, List.of()), null));
        }
        var ids = found.map(ShopOrder::getId).toList();
        var itemsByOrder = orderItems.findByOrderIdInOrderById(ids).stream()
                .collect(Collectors.groupingBy(ShopOrderItem::getOrderId));
        var shipmentsByOrder = shipments.findByOrderIdInOrderById(ids).stream()
                .collect(Collectors.groupingBy(ShopShipment::getOrderId));
        return found.map(order -> {
            var items = itemsByOrder.getOrDefault(order.getId(), List.of());
            return new AdminOrderRow(new OrderView(order, items),
                    Delivery.of(order, items, shipmentsByOrder.getOrDefault(order.getId(), List.of())));
        });
    }

    /** How many orders are sent in part (일부 발송). */
    @Transactional(readOnly = true)
    public long partialCount() {
        return orders.countPartial();
    }

    /** How many paid orders wait for their 현금영수증. */
    @Transactional(readOnly = true)
    public long receiptPendingCount() {
        return orders.countReceiptPending();
    }

    /** How many orders each status has, for the tabs. */
    @Transactional(readOnly = true)
    public Map<OrderStatus, Long> counts() {
        var counts = new EnumMap<OrderStatus, Long>(OrderStatus.class);
        for (var row : orders.countByStatus()) {
            counts.put((OrderStatus) row[0], (Long) row[1]);
        }
        return counts;
    }

    /** The order with its recipient; the opening is audited (order number only). */
    public AdminOrderView view(Long orderId) {
        var order = find(orderId);
        audit.recordAdminAction(ShopAuditAction.SHOP_ORDER_VIEW, String.valueOf(orderId));
        var items = orderItems.findByOrderIdOrderById(orderId);
        return AdminOrderView.of(order, items, Delivery.of(order, items, shipments.findByOrderIdOrderById(orderId)),
                events.forAdmin(orderId), returns.views(orderId), cards.info(orderId).orElse(null));
    }

    /** Moves the order to the next step; refuses any other step (e.g. one already taken by another administrator). */
    public void advance(Long orderId, OrderStatus next) {
        var order = orders.lockById(orderId).orElseThrow(ShopOrderAdmin::notFound);
        if (!order.advanceTo(next)) {
            throw new BusinessException(HttpStatus.CONFLICT, "지금 상태(" + order.getStatus().label()
                    + ")에서는 그 단계로 바꿀 수 없습니다. 화면을 새로 고쳐 주세요.");
        }
        events.byAdmin(orderId, OrderEventKind.STATUS, next.name());
        audit.recordAdminAction(ShopAuditAction.SHOP_ORDER_STATUS, String.valueOf(orderId), "status=" + next.name());
    }

    /** Records that the 현금영수증 the member asked for was issued (at 홈택스, by hand) once the deposit came. */
    public void cashReceiptIssued(Long orderId) {
        var order = orders.lockById(orderId).orElseThrow(ShopOrderAdmin::notFound);
        if (order.getStatus() == OrderStatus.AWAITING_DEPOSIT || order.getStatus() == OrderStatus.CANCELED) {
            throw new BusinessException(HttpStatus.CONFLICT, "입금이 확인된 주문만 현금영수증을 발행할 수 있습니다.");
        }
        if (!order.markCashReceiptIssued()) {
            throw new BusinessException(HttpStatus.CONFLICT, "현금영수증을 신청하지 않았거나 이미 발행한 주문입니다.");
        }
        events.byAdmin(orderId, OrderEventKind.CASH_RECEIPT, null);
        audit.recordAdminAction(ShopAuditAction.SHOP_CASH_RECEIPT_ISSUED, String.valueOf(orderId));
    }

    /** Cancels the order and puts the stock back; a paid card order is canceled at Toss, a paid bank order refunded by hand. */
    public void cancel(Long orderId) {
        var order = orders.lockById(orderId).orElseThrow(ShopOrderAdmin::notFound);
        if (!order.cancelableByShop()) {
            throw new BusinessException(HttpStatus.CONFLICT, "완료되었거나 이미 취소된 주문입니다.");
        }
        var paid = order.getStatus() != OrderStatus.AWAITING_DEPOSIT;
        shopOrders.cancelAndReturnStock(order);
        cards.refund(order, order.getTotal(), "쇼핑몰이 주문을 취소했습니다.");
        events.byAdmin(orderId, OrderEventKind.CANCELED, null);
        audit.recordAdminAction(ShopAuditAction.SHOP_ORDER_ADMIN_CANCEL, String.valueOf(orderId), "paid=" + paid);
    }

    private ShopOrder find(Long orderId) {
        return orders.findById(orderId).orElseThrow(ShopOrderAdmin::notFound);
    }

    private static BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다.");
    }
}
