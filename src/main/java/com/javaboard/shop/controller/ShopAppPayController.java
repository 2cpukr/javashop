package com.javaboard.shop.controller;

import com.javaboard.shop.dto.OrderResponse;
import com.javaboard.shop.service.ShopOrders;
import com.javaboard.shop.service.pay.ShopCardPayments;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.NOT_FOUND;

/**
 * Card payment in the app: the app opens 토스페이먼츠' window itself (in its own web view) with what {@code GET pay}
 * answers, catches Toss's return to {@code successUrl} and sends its payment key here to be approved, as the web's
 * success page does.
 */
@RestController
@RequestMapping("/api/v1/shop/orders/{id}/pay")
public class ShopAppPayController {

    private final ShopCardPayments cards;
    private final ShopOrders orders;

    public ShopAppPayController(ShopCardPayments cards, ShopOrders orders) {
        this.cards = cards;
        this.orders = orders;
    }

    /** What the payment window needs: the client key (widget or API key), Toss's order number, name and amount. */
    @GetMapping
    public PayStart start(@PathVariable Long id, Authentication authentication) {
        var page = cards.start(ShopMember.id(authentication), id);
        return new PayStart(ShopPayController.SCRIPT, page.clientKey(), page.widget(), page.pgOrderId(),
                page.orderName(), page.order().getTotal(), page.order().getDepositDueAt().toString());
    }

    /** Approves the payment Toss returned ({@code paymentKey}, {@code orderId} is Toss's order number, {@code amount}). */
    @PostMapping("/confirm")
    public OrderResponse confirm(@PathVariable Long id, @RequestBody PayConfirm body, Authentication authentication) {
        var userId = ShopMember.id(authentication);
        cards.confirm(userId, body.paymentKey(), body.orderId(), body.amount() == null ? -1 : body.amount());
        return orders.mine(userId, id).map(OrderResponse::of).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
    }

    public record PayStart(String script, String clientKey, boolean widget, String orderId, String orderName,
                           long amount, String payBy) {
    }

    public record PayConfirm(String paymentKey, String orderId, Long amount) {
    }
}
