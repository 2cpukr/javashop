package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.OrderEventKind;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.domain.PaymentMethod;
import com.javaboard.shop.domain.Recipient;
import com.javaboard.shop.domain.ShopAddress;
import com.javaboard.shop.domain.ShopConsent;
import com.javaboard.shop.domain.ShopOrder;
import com.javaboard.shop.domain.ShopOrderItem;
import com.javaboard.shop.dto.CartLine;
import com.javaboard.shop.dto.OrderRequest;
import com.javaboard.shop.dto.OrderView;
import com.javaboard.shop.repository.ShopAddressRepository;
import com.javaboard.shop.repository.ShopConsentRepository;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * A member's orders: placing one from the cart (bank transfer), canceling one not yet paid, and reading their own.
 * Each change is in the member audit log in the same transaction, with the order number only.
 */
@Service
@Transactional
public class ShopOrders {

    private final ShopCart cart;
    private final ShopOrderRepository orders;
    private final ShopOrderItemRepository orderItems;
    private final ShopStock stock;
    private final ShopConsentRepository consents;
    private final ShopAddressRepository addresses;
    private final OrderMoney money;
    private final OrderSupport support;

    public ShopOrders(ShopCart cart, ShopOrderRepository orders, ShopOrderItemRepository orderItems,
                      ShopStock stock, ShopConsentRepository consents, ShopAddressRepository addresses,
                      OrderMoney money, OrderSupport support) {
        this.cart = cart;
        this.orders = orders;
        this.orderItems = orderItems;
        this.stock = stock;
        this.consents = consents;
        this.addresses = addresses;
        this.money = money;
        this.support = support;
    }

    @Transactional(readOnly = true)
    public boolean consentNeeded(Long userId) {
        return !consents.existsById(userId);
    }

    @Transactional(readOnly = true)
    public Optional<Recipient> savedAddress(Long userId) {
        return addresses.findById(userId).map(ShopAddress::recipient);
    }

    /** Whether the order form offers card payment (토스페이먼츠 on, with keys that fit). */
    @Transactional(readOnly = true)
    public boolean cardReady() {
        return money.cardReady();
    }

    /** The service time zone's date today (installation dates start tomorrow). */
    public LocalDate today() {
        return LocalDate.now(support.timeZone().zone());
    }

    /**
     * Makes an order of the chosen cart lines (all of them when none is chosen) with the chosen coupons and takes those
     * lines out of the cart; refuses when a line can no longer be ordered or a coupon used.
     */
    public ShopOrder place(Long userId, OrderRequest request) {
        var member = support.members().requireActive(userId);
        var lines = cart.lines(userId, request.lines());
        if (lines.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "주문할 상품이 장바구니에 없습니다.");
        }
        var installation = lines.stream().anyMatch(CartLine::install);
        var method = request.paymentMethod();
        if (method == PaymentMethod.CARD && !money.cardReady()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "payment", "지금은 카드 결제를 쓸 수 없습니다. 무통장 입금을 골라 주세요.");
        }
        var consentNeeded = consentNeeded(userId);
        request.check(today(), installation, consentNeeded);
        var priced = money.pricing().price(userId, lines, request.postcode(), request.coupons());
        stock.checkHeld(userId, lines);
        for (var line : lines) {
            if (!line.available() || !stock.take(line)) {
                throw new BusinessException(HttpStatus.CONFLICT, line.name() + ": 지금은 주문할 수 없거나 재고가 모자랍니다.");
            }
        }
        var recipient = request.recipient();
        var order = new ShopOrder(userId, recipient, installation ? request.installDate() : null,
                installation ? OrderRequestText.orNull(request.installRequest()) : null, method,
                method == PaymentMethod.CARD ? null : request.depositorName().strip());
        var totals = priced.totals();
        var days = Math.clamp(money.settings().getInt(ShopSettings.DEPOSIT_DAYS, ShopSettings.DEFAULT_DEPOSIT_DAYS), 1, 30);
        var due = method == PaymentMethod.CARD ? Duration.ofMinutes(money.cardWaitMinutes()) : Duration.ofDays(days);
        var receipt = request.receipt();
        if (receipt.isPresent()) {
            order.askCashReceipt(receipt.get(), request.cashReceiptNumber().strip());
        }
        order.setTotals(totals.goods(), totals.installation(), totals.shipping(), totals.extraShipping(),
                totals.extra().region(), totals.discount(),
                Instant.now().plus(due));
        order = orders.save(order);
        money.coupons().useOn(userId, order.getId(), priced.applied());
        for (var line : lines) {
            var item = new ShopOrderItem(order.getId(), line.productId(), line.name(), line.price(), line.install(),
                    line.install() ? line.installFee() : 0, line.quantity());
            item.ofOption(line.optionId(), line.extra());
            orderItems.save(item);
        }
        cart.clear(userId, lines);
        if (consentNeeded) {
            consents.save(new ShopConsent(userId));
        }
        if (request.keepAddress()) {
            addresses.findById(userId).ifPresentOrElse(saved -> saved.keep(recipient),
                    () -> addresses.save(new ShopAddress(userId, recipient)));
        }
        support.events().byMember(order.getId(), OrderEventKind.PLACED, order.card() ? OrderEventKind.CARD : null);
        support.audit().recordMemberAction(ShopAuditAction.SHOP_ORDER_PLACE, member, "order=" + order.getId());
        return order;
    }

    /** The member's bank-transfer orders waiting for their deposit, oldest first (card orders wait on the pay page). */
    @Transactional(readOnly = true)
    public List<ShopOrder> awaitingDeposit(Long userId) {
        return orders.findByUserIdAndStatusOrderByIdAsc(userId, OrderStatus.AWAITING_DEPOSIT).stream()
                .filter(order -> !order.card()).toList();
    }

    /** Cancels the member's order while it waits for the deposit, and puts the stock back. */
    public void cancel(Long userId, Long orderId) {
        var member = support.members().requireActive(userId);
        var order = orders.lockById(orderId).filter(found -> userId.equals(found.getUserId()))
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다."));
        if (!order.cancelable()) {
            throw new BusinessException(HttpStatus.CONFLICT, "입금 확인 뒤에는 쇼핑몰에 문의해 주세요.");
        }
        cancelAndReturnStock(order);
        support.events().byMember(orderId, OrderEventKind.CANCELED, null);
        support.audit().recordMemberAction(ShopAuditAction.SHOP_ORDER_CANCEL, member, "order=" + orderId);
    }

    /** Cancels an order whose deposit time has passed (ShopOrderExpiry); false if it was paid or canceled meanwhile. */
    public boolean expire(Long orderId) {
        var order = orders.lockById(orderId).orElse(null);
        if (order == null || !order.cancelable() || order.getDepositDueAt() == null
                || order.getDepositDueAt().isAfter(Instant.now())) {
            return false;
        }
        cancelAndReturnStock(order);
        support.events().bySystem(orderId, OrderEventKind.EXPIRED, order.card() ? OrderEventKind.CARD : null);
        support.audit().recordSystemAction(ShopAuditAction.SHOP_ORDER_EXPIRE, String.valueOf(orderId),
                order.card() ? "reason=payment_due" : "reason=deposit_due");
        return true;
    }

    @Transactional(readOnly = true)
    public List<OrderView> mine(Long userId) {
        var mine = orders.findByUserIdOrderByIdDesc(userId);
        var itemsByOrder = orderItems.findByOrderIdInOrderById(mine.stream().map(ShopOrder::getId).toList()).stream()
                .collect(Collectors.groupingBy(ShopOrderItem::getOrderId));
        return mine.stream().map(order -> new OrderView(order, itemsByOrder.getOrDefault(order.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<OrderView> mine(Long userId, Long orderId) {
        return orders.findByIdAndUserId(orderId, userId)
                .map(order -> new OrderView(order, orderItems.findByOrderIdOrderById(orderId)));
    }

    /** Cancels the order, puts its stock back and gives its coupons back (members, the deposit deadline and the shop's administrators). */
    void cancelAndReturnStock(ShopOrder order) {
        order.cancel();
        money.coupons().giveBack(order.getId());
        orderItems.findByOrderIdOrderById(order.getId()).forEach(stock::giveBack);
    }

    /** Text the form may leave empty. */
    private static final class OrderRequestText {
        static String orNull(String value) {
            return value == null || value.isBlank() ? null : value.strip();
        }
    }
}
