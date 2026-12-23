package com.javaboard.shop.service.pay;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.OrderEventKind;
import com.javaboard.shop.domain.ShopOrder;
import com.javaboard.shop.domain.ShopOrderItem;
import com.javaboard.shop.domain.ShopPayment;
import com.javaboard.shop.dto.PaymentInfo;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.repository.ShopPaymentRepository;
import com.javaboard.shop.service.OrderSupport;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/**
 * Card orders paid through 토스페이먼츠. The member opens the pay page ({@link #start}), pays in Toss's window and comes
 * back with Toss's payment key; {@link #confirm} checks the order (theirs, still waiting, the same amount) and asks Toss
 * to approve it. An order canceled meanwhile (its payment time passed) is never approved, so nothing is charged. The
 * shop's cancels and refunds give the money back through Toss ({@link #refund}).
 */
@Service
@Transactional
public class ShopCardPayments {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final ShopOrderRepository orders;
    private final ShopOrderItemRepository orderItems;
    private final ShopPaymentRepository payments;
    private final ShopPaymentSettings settings;
    private final TossClient toss;
    private final OrderSupport support;

    public ShopCardPayments(ShopOrderRepository orders, ShopOrderItemRepository orderItems,
                            ShopPaymentRepository payments, ShopPaymentSettings settings, TossClient toss,
                            OrderSupport support) {
        this.orders = orders;
        this.orderItems = orderItems;
        this.payments = payments;
        this.settings = settings;
        this.toss = toss;
        this.support = support;
    }

    /** What the pay page needs: the order, the client key, Toss's order number and the order's name. */
    public record PayPage(ShopOrder order, List<ShopOrderItem> items, String clientKey, boolean widget,
                          String pgOrderId, String orderName, int waitMinutes) {
    }

    public PayPage start(Long userId, Long orderId) {
        var order = orders.lockById(orderId).filter(found -> userId.equals(found.getUserId()))
                .orElseThrow(ShopCardPayments::notFound);
        if (!order.card() || !order.cancelable()) {
            throw new BusinessException(HttpStatus.CONFLICT, "결제할 수 없는 주문입니다. 결제 시간이 지났으면 다시 주문해 주세요.");
        }
        var now = settings.current();
        if (!settings.cardReady()) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "지금은 카드 결제를 쓸 수 없습니다. 쇼핑몰에 문의해 주세요.");
        }
        var payment = payments.findById(orderId).orElseGet(() ->
                payments.save(new ShopPayment(orderId, ShopPayment.TOSS, pgOrderId(orderId), order.getTotal())));
        var items = orderItems.findByOrderIdOrderById(orderId);
        return new PayPage(order, items, now.clientKey(), now.clientKey().contains("_gck_"), payment.getPgOrderId(),
                orderName(items), now.waitMinutes());
    }

    /**
     * Approves the payment the member finished in Toss's window and marks the order paid; returns the order's id.
     * Coming back twice with the same payment (a reload) is fine.
     */
    public Long confirm(Long userId, String paymentKey, String pgOrderId, long amount) {
        if (paymentKey == null || paymentKey.isBlank() || paymentKey.length() > 200) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "결제 정보가 없습니다.");
        }
        var payment = payments.findByPgOrderId(pgOrderId == null ? "" : pgOrderId).orElseThrow(ShopCardPayments::notFound);
        var order = orders.lockById(payment.getOrderId()).filter(found -> userId.equals(found.getUserId()))
                .orElseThrow(ShopCardPayments::notFound);
        if (payment.approved()) {
            if (paymentKey.equals(payment.getPaymentKey())) {
                return order.getId();
            }
            throw new BusinessException(HttpStatus.CONFLICT, "이미 결제한 주문입니다.");
        }
        if (!order.card() || !order.cancelable()) {
            throw new BusinessException(HttpStatus.CONFLICT, "결제 시간이 지나 취소된 주문입니다. 결제되지 않았으니 다시 주문해 주세요.");
        }
        if (amount != payment.getAmount() || amount != order.getTotal()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "결제 금액이 주문 금액과 다릅니다. 결제되지 않았으니 다시 해 주세요.");
        }
        var approved = toss.confirm(paymentKey, pgOrderId, amount);
        payment.approve(paymentKey, approved.method(), approved.cardCompany(), approved.approvalNumber(),
                approved.receiptUrl(), approved.approvedAt());
        order.markCardPaid();
        support.events().byMember(order.getId(), OrderEventKind.CARD_PAID,
                approved.cardCompany() == null ? "" : approved.cardCompany());
        support.audit().recordMemberAction(ShopAuditAction.SHOP_ORDER_CARD_PAY,
                support.members().requireActive(userId), "order=" + order.getId());
        return order.getId();
    }

    /**
     * Gives back up to {@code amount} won of a card order's payment through Toss (the shop's cancel or refund, in its
     * transaction); returns what was given back, 0 for an order not paid by card.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public long refund(ShopOrder order, long amount, String reason) {
        if (!order.card()) {
            return 0;
        }
        var payment = payments.findById(order.getId()).filter(ShopPayment::approved).orElse(null);
        var giving = payment == null ? 0 : Math.min(amount, payment.cancelable());
        if (giving <= 0) {
            return 0;
        }
        toss.cancel(payment.getPaymentKey(), giving, reason,
                "cancel-" + payment.getPgOrderId() + "-" + payment.getCanceledAmount() + "-" + giving);
        payment.canceled(giving);
        support.events().byAdmin(order.getId(), OrderEventKind.CARD_CANCELED, String.valueOf(giving));
        support.audit().recordAdminAction(ShopAuditAction.SHOP_ORDER_CARD_CANCEL, String.valueOf(order.getId()),
                "amount=" + giving);
        return giving;
    }

    /** The member's order that Toss's order number belongs to (for the "다시 결제하기" link). */
    @Transactional(readOnly = true)
    public Optional<Long> orderOf(Long userId, String pgOrderId) {
        return pgOrderId == null ? Optional.empty() : payments.findByPgOrderId(pgOrderId).map(ShopPayment::getOrderId)
                .flatMap(id -> orders.findByIdAndUserId(id, userId)).map(ShopOrder::getId);
    }

    @Transactional(readOnly = true)
    public Optional<PaymentInfo> info(Long orderId) {
        return payments.findById(orderId).map(PaymentInfo::of);
    }

    private static String pgOrderId(Long orderId) {
        var random = new byte[6];
        RANDOM.nextBytes(random);
        return "shop-" + orderId + "-" + HexFormat.of().formatHex(random);
    }

    private static String orderName(List<ShopOrderItem> items) {
        if (items.isEmpty()) {
            return "주문";
        }
        var first = items.getFirst().getProductName();
        var name = items.size() == 1 ? first : first + " 외 " + (items.size() - 1) + "건";
        return name.length() > 100 ? name.substring(0, 100) : name;
    }

    private static BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다.");
    }
}
