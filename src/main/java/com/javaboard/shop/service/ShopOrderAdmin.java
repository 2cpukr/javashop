package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.domain.ShopOrder;
import com.javaboard.shop.domain.ShopOrderItem;
import com.javaboard.shop.dto.AdminOrderView;
import com.javaboard.shop.dto.OrderView;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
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
    private final ShopOrders shopOrders;
    private final AuditRecorder audit;

    public ShopOrderAdmin(ShopOrderRepository orders, ShopOrderItemRepository orderItems, ShopOrders shopOrders,
                          AuditRecorder audit) {
        this.orders = orders;
        this.orderItems = orderItems;
        this.shopOrders = shopOrders;
        this.audit = audit;
    }

    /** One page (1-based) of orders of a status ({@code null} = all), of a depositor name (blank = any). */
    @Transactional(readOnly = true)
    public Page<OrderView> list(OrderStatus status, String depositor, int page) {
        var name = depositor == null || depositor.isBlank() ? null : depositor.strip();
        var found = orders.findForAdmin(status, name, PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE));
        var itemsByOrder = found.isEmpty() ? Map.<Long, List<ShopOrderItem>>of()
                : orderItems.findByOrderIdInOrderById(found.map(ShopOrder::getId).toList()).stream()
                .collect(Collectors.groupingBy(ShopOrderItem::getOrderId));
        return found.map(order -> new OrderView(order, itemsByOrder.getOrDefault(order.getId(), List.of())));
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
        return AdminOrderView.of(order, orderItems.findByOrderIdOrderById(orderId));
    }

    /** Moves the order to the next step; refuses any other step (e.g. one already taken by another administrator). */
    public void advance(Long orderId, OrderStatus next) {
        var order = orders.lockById(orderId).orElseThrow(ShopOrderAdmin::notFound);
        if (!order.advanceTo(next)) {
            throw new BusinessException(HttpStatus.CONFLICT, "지금 상태(" + order.getStatus().label()
                    + ")에서는 그 단계로 바꿀 수 없습니다. 화면을 새로 고쳐 주세요.");
        }
        audit.recordAdminAction(ShopAuditAction.SHOP_ORDER_STATUS, String.valueOf(orderId), "status=" + next.name());
    }

    /** Cancels the order and puts the stock back; a paid order is refunded by hand. */
    public void cancel(Long orderId) {
        var order = orders.lockById(orderId).orElseThrow(ShopOrderAdmin::notFound);
        if (!order.cancelableByShop()) {
            throw new BusinessException(HttpStatus.CONFLICT, "완료되었거나 이미 취소된 주문입니다.");
        }
        var paid = order.getStatus() != OrderStatus.AWAITING_DEPOSIT;
        shopOrders.cancelAndReturnStock(order);
        audit.recordAdminAction(ShopAuditAction.SHOP_ORDER_ADMIN_CANCEL, String.valueOf(orderId), "paid=" + paid);
    }

    private ShopOrder find(Long orderId) {
        return orders.findById(orderId).orElseThrow(ShopOrderAdmin::notFound);
    }

    private static BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다.");
    }
}
