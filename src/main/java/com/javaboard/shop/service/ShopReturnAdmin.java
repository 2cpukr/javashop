package com.javaboard.shop.service;

import com.javaboard.shop.service.pay.ShopCardPayments;
import com.javaboard.exception.BusinessException;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.OrderEventKind;
import com.javaboard.shop.domain.ReturnKind;
import com.javaboard.shop.domain.ShopReturn;
import com.javaboard.shop.dto.ReturnDecision;
import com.javaboard.shop.repository.ShopCarrierRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The shop's handling of 반품·교환·취소 requests: 받기 (with an optional pickup invoice), 거절 (the reason is shown to
 * the member), 도착 확인, 환불 완료 (the amount sent by hand, or canceled at Toss for a card order; a return's products can go back to stock, a cancel
 * cancels the order as ShopOrderAdmin does) and 교환 끝. Each step is in the order's history and the shop's log; the
 * refund account is shown only through {@link #account}, which is audited too.
 */
@Service
@Transactional
public class ShopReturnAdmin {

    private final ShopReturnRecords records;
    private final ShopOrderRepository orders;
    private final ShopStock stock;
    private final ShopCarrierRepository carriers;
    private final ShopOrders shopOrders;
    private final OrderSupport support;
    private final ShopCardPayments cards;

    public ShopReturnAdmin(ShopReturnRecords records, ShopOrderRepository orders, ShopStock stock,
                           ShopCarrierRepository carriers, ShopOrders shopOrders, OrderSupport support,
                           ShopCardPayments cards) {
        this.cards = cards;
        this.records = records;
        this.orders = orders;
        this.stock = stock;
        this.carriers = carriers;
        this.shopOrders = shopOrders;
        this.support = support;
    }

    @Transactional(readOnly = true)
    public long openOrderCount() {
        return records.openOrderCount();
    }

    public void accept(Long id, ReturnDecision decision) {
        var request = records.lock(id);
        var carrier = decision.carrierId() == null ? null : carriers.findById(decision.carrierId())
                .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "carrierId", "택배사를 찾을 수 없습니다."));
        var invoice = decision.invoice() == null || decision.invoice().isBlank() ? null : decision.invoice().strip();
        if (invoice != null && carrier == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "carrierId", "회수 송장의 택배사를 골라 주세요.");
        }
        if (!request.accept(carrier == null ? null : carrier.getName(), invoice)) {
            throw conflict();
        }
        var pickup = carrier == null ? "" : invoice == null ? carrier.getName() + " -" : carrier.getName() + " " + invoice;
        step(request, OrderEventKind.RETURN_ACCEPTED, OrderEventKind.join(request.getKind().name(), pickup),
                ShopAuditAction.SHOP_RETURN_ACCEPT);
    }

    public void reject(Long id, ReturnDecision decision) {
        var request = records.lock(id);
        var why = decision.reason() == null ? "" : decision.reason().strip();
        if (why.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "reason", "회원에게 보일 거절 이유를 적어 주세요.");
        }
        if (!request.reject(why)) {
            throw conflict();
        }
        records.endKeepingAccount(id);
        step(request, OrderEventKind.RETURN_REJECTED, OrderEventKind.join(request.getKind().name(), why),
                ShopAuditAction.SHOP_RETURN_REJECT);
    }

    public void arrived(Long id) {
        var request = records.lock(id);
        if (!request.arrive()) {
            throw conflict();
        }
        step(request, OrderEventKind.RETURN_ARRIVED, request.getKind().name(), ShopAuditAction.SHOP_RETURN_ARRIVED);
    }

    public void refund(Long id, ReturnDecision decision) {
        var request = records.lock(id);
        var order = orders.lockById(request.getOrderId()).orElseThrow(ShopReturnAdmin::conflict);
        var left = order.getTotal() - ShopReturnRecords.refunded(records.ofOrder(order.getId()));
        // Another request of the order may have been refunded since this one was made.
        var amount = decision.amount() == null ? Math.min(request.expectedRefund(), left) : decision.amount();
        if (amount > left) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "amount", left == order.getTotal()
                    ? "환불 금액은 주문 금액보다 클 수 없습니다."
                    : "이 주문은 이미 환불한 금액을 빼고 " + String.format("%,d", left) + "원까지 환불할 수 있습니다.");
        }
        if (request.getKind() == ReturnKind.CANCEL && !order.cancelableByShop()) {
            throw new BusinessException(HttpStatus.CONFLICT, "보냈거나 이미 취소된 주문입니다. 반품으로 처리해 주세요.");
        }
        if (!request.refund(amount)) {
            throw conflict();
        }
        cards.refund(order, amount, request.getKind().label() + " 환불");
        if (request.getKind() == ReturnKind.CANCEL) {
            shopOrders.cancelAndReturnStock(order);
            support.events().byAdmin(order.getId(), OrderEventKind.CANCELED, null);
        } else if (!Boolean.FALSE.equals(decision.restock())) {
            records.itemsOf(request).forEach(stock::giveBack);
        }
        records.endKeepingAccount(id);
        step(request, OrderEventKind.REFUNDED, String.valueOf(amount), ShopAuditAction.SHOP_RETURN_REFUND);
    }

    public void exchanged(Long id) {
        var request = records.lock(id);
        if (!request.exchanged()) {
            throw conflict();
        }
        step(request, OrderEventKind.EXCHANGED, null, ShopAuditAction.SHOP_RETURN_EXCHANGED);
    }

    /** The refund account, for sending the money; every look is audited. */
    public String account(Long id) {
        var request = records.lock(id);
        var account = records.account(id).orElseThrow(() ->
                new BusinessException(HttpStatus.NOT_FOUND, "계좌가 없거나 보관 기간이 지나 지웠습니다."));
        support.audit().recordAdminAction(ShopAuditAction.SHOP_REFUND_ACCOUNT_VIEW, String.valueOf(request.getId()),
                "order=" + request.getOrderId());
        return account.label();
    }

    private void step(ShopReturn request, OrderEventKind kind, String detail, ShopAuditAction action) {
        support.events().byAdmin(request.getOrderId(), kind, detail);
        support.audit().recordAdminAction(action, String.valueOf(request.getId()),
                "order=" + request.getOrderId() + ",kind=" + request.getKind().name());
    }

    private static BusinessException conflict() {
        return new BusinessException(HttpStatus.CONFLICT, "이 단계에서는 할 수 없습니다. 화면을 새로 열어 주세요.");
    }
}
