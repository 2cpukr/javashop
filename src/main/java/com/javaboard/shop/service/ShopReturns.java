package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.OrderEventKind;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.domain.ReturnKind;
import com.javaboard.shop.domain.ReturnStatus;
import com.javaboard.shop.domain.ShopOrder;
import com.javaboard.shop.domain.ShopOrderItem;
import com.javaboard.shop.domain.ShopRefundAccount;
import com.javaboard.shop.domain.ShopReturn;
import com.javaboard.shop.domain.ShopShipment;
import com.javaboard.shop.dto.ReturnOptions;
import com.javaboard.shop.dto.ReturnRequest;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.repository.ShopShipmentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * A member's 반품·교환 of received products (within the shop's days from delivery, not installed ones) and 취소
 * request of a paid order not sent yet. A return gives back what was paid for the products (coupons taken off,
 * {@link ShopPaidPrices}), and an order's refunds never more than its total. The shop handles them in ShopReturnAdmin.
 */
@Service
@Transactional
public class ShopReturns {

    private final ShopOrderRepository orders;
    private final ShopOrderItemRepository orderItems;
    private final ShopShipmentRepository shipments;
    private final ShopReturnRecords records;
    private final ShopReturnPolicy policy;
    private final OrderSupport support;
    private final ShopPaidPrices paidPrices;

    public ShopReturns(ShopOrderRepository orders, ShopOrderItemRepository orderItems, ShopShipmentRepository shipments,
                       ShopReturnRecords records, ShopReturnPolicy policy, OrderSupport support,
                       ShopPaidPrices paidPrices) {
        this.orders = orders;
        this.orderItems = orderItems;
        this.shipments = shipments;
        this.records = records;
        this.policy = policy;
        this.support = support;
        this.paidPrices = paidPrices;
    }

    @Transactional(readOnly = true)
    public ReturnOptions options(Long userId, Long orderId) {
        var order = orders.findByIdAndUserId(orderId, userId).orElseThrow(ShopReturns::notFound);
        var rules = policy.current();
        var requests = records.ofOrder(orderId);
        var lines = returnable(order, rules.days(), requests);
        var paid = lines.isEmpty() ? Map.<Long, Long>of() : paidPrices.of(orderId);
        var until = lines.stream().map(Returnable::until).max(Comparator.naturalOrder()).orElse(null);
        return new ReturnOptions(lines.stream().map(line -> new ReturnOptions.Line(line.item().getId(),
                line.item().label(), paid.get(line.item().getId()))).toList(), until, rules.days(), rules.shipping(),
                cancelable(order, requests), order.getTotal(), records.views(orderId), order.card());
    }

    public ShopReturn request(Long userId, Long orderId, ReturnRequest request) {
        var member = support.members().requireActive(userId);
        var order = orders.lockById(orderId).filter(found -> userId.equals(found.getUserId()))
                .orElseThrow(ShopReturns::notFound);
        var kind = request.kindOf();
        var reason = kind == ReturnKind.CANCEL ? null : request.reasonOf();
        request.check(kind, !order.card());
        var requests = records.ofOrder(orderId);
        List<ShopOrderItem> items;
        long goods;
        long shipping = 0;
        if (kind == ReturnKind.CANCEL) {
            if (!cancelable(order, requests)) {
                throw new BusinessException(HttpStatus.CONFLICT, "취소 요청은 입금 확인 뒤 보내기 전까지 한 번 할 수 있습니다.");
            }
            items = List.of();
            goods = order.getTotal();
        } else {
            var open = returnable(order, policy.current().days(), requests).stream()
                    .collect(Collectors.toMap(line -> line.item().getId(), Returnable::item));
            var chosen = new HashSet<>(request.items());
            if (chosen.isEmpty() || !open.keySet().containsAll(chosen)) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "items", "돌려보낼 상품을 골라 주세요(받은 날부터 "
                        + policy.current().days() + "일 안의 상품만).");
            }
            items = chosen.stream().map(open::get).sorted(Comparator.comparing(ShopOrderItem::getId)).toList();
            var paid = paidPrices.of(orderId);
            goods = Math.min(items.stream().mapToLong(item -> paid.get(item.getId())).sum(),
                    order.getTotal() - ShopReturnRecords.refunded(requests));
            shipping = reason.memberPays() ? policy.current().shipping() * 2 : 0;
        }
        var account = kind.refunds() && !order.card() ? new ShopRefundAccount(null, request.bank(), request.accountNumber(), request.holder())
                : null;
        var saved = records.save(new ShopReturn(orderId, kind, reason, request.detail(), goods, shipping), items, account);
        support.events().byMember(orderId, OrderEventKind.RETURN_REQUESTED, OrderEventKind.join(kind.name(),
                clip(items.stream().map(ShopOrderItem::label).collect(Collectors.joining(", ")))));
        support.audit().recordMemberAction(ShopAuditAction.SHOP_RETURN_REQUEST, member,
                "order=" + orderId + ",kind=" + kind.name());
        return saved;
    }

    /** A paid order not sent yet, without a cancel request still open or refunded. */
    private static boolean cancelable(ShopOrder order, List<ShopReturn> requests) {
        return (order.getStatus() == OrderStatus.PAID || order.getStatus() == OrderStatus.PREPARING)
                && requests.stream().noneMatch(request -> request.getKind() == ReturnKind.CANCEL
                && request.getStatus() != ReturnStatus.REJECTED);
    }

    /** Received products (a delivered parcel, not installed) within {@code days} and not asked back yet. */
    private List<Returnable> returnable(ShopOrder order, int days, List<ShopReturn> requests) {
        if (order.getStatus() != OrderStatus.SHIPPING && order.getStatus() != OrderStatus.DONE) {
            return List.of();
        }
        var zone = support.timeZone().zone();
        var today = LocalDate.now(zone);
        Map<Long, ShopShipment> parcels = shipments.findByOrderIdOrderById(order.getId()).stream()
                .collect(Collectors.toMap(ShopShipment::getId, parcel -> parcel));
        var taken = records.takenItems(requests);
        return orderItems.findByOrderIdOrderById(order.getId()).stream()
                .filter(item -> !item.isInstall() && item.getShipmentId() != null && !taken.contains(item.getId()))
                .map(item -> new Returnable(item, deadline(parcels.get(item.getShipmentId()), days, zone)))
                .filter(line -> line.until() != null && !today.isAfter(line.until())).toList();
    }

    private static LocalDate deadline(ShopShipment parcel, int days, ZoneId zone) {
        return parcel == null || parcel.getDeliveredAt() == null ? null
                : LocalDate.ofInstant(parcel.getDeliveredAt(), zone).plusDays(days);
    }

    private static String clip(String text) {
        return text.length() > 150 ? text.substring(0, 149) + "…" : text;
    }

    private static BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다.");
    }

    private record Returnable(ShopOrderItem item, LocalDate until) {
    }
}
