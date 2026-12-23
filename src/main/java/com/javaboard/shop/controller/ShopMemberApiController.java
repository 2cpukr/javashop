package com.javaboard.shop.controller;

import com.javaboard.service.request.RequestKeys;
import com.javaboard.shop.domain.Recipient;
import com.javaboard.shop.dto.CartLine;
import com.javaboard.shop.dto.OrderRequest;
import com.javaboard.shop.dto.OrderResponse;
import com.javaboard.shop.dto.OrderTracking;
import com.javaboard.shop.service.ShopCart;
import com.javaboard.shop.service.ShopOrderTracking;
import com.javaboard.shop.service.ShopReturns;
import com.javaboard.shop.dto.ReturnOptions;
import com.javaboard.shop.dto.ReturnRequest;
import com.javaboard.shop.service.ShopOrders;
import com.javaboard.shop.service.ShopPricing;
import com.javaboard.shop.service.ShopSettings;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * The cart and orders for the shop app (javashop-react), under javaboard's app API, which needs the app's sign-in.
 * The same services as the web pages.
 */
@RestController
@RequestMapping("/api/v1/shop")
public class ShopMemberApiController {

    private final ShopCart cart;
    private final ShopOrders orders;
    private final RequestKeys requestKeys;
    private final ShopSettings settings;
    private final ShopPricing pricing;
    private final ShopOrderTracking tracking;
    private final ShopReturns returns;

    public ShopMemberApiController(ShopCart cart, ShopOrders orders, ShopSettings settings, RequestKeys requestKeys,
                                   ShopPricing pricing, ShopOrderTracking tracking, ShopReturns returns) {
        this.tracking = tracking;
        this.returns = returns;
        this.requestKeys = requestKeys;
        this.cart = cart;
        this.orders = orders;
        this.settings = settings;
        this.pricing = pricing;
    }

    @GetMapping("/cart")
    public CartResponse cart(Authentication authentication) {
        return cartOf(ShopMember.id(authentication));
    }

    @PostMapping("/cart")
    public CartResponse add(@RequestBody AddRequest request, Authentication authentication) {
        var userId = ShopMember.id(authentication);
        cart.add(userId, request.productId(), request.optionId(), Boolean.TRUE.equals(request.install()),
                request.quantity() == null ? 1 : request.quantity());
        return cartOf(userId);
    }

    @PatchMapping("/cart/{id}")
    public CartResponse quantity(@PathVariable Long id, @RequestBody QuantityRequest request, Authentication authentication) {
        var userId = ShopMember.id(authentication);
        cart.setQuantity(userId, id, request.quantity());
        return cartOf(userId);
    }

    @DeleteMapping("/cart/{id}")
    public CartResponse remove(@PathVariable Long id, Authentication authentication) {
        var userId = ShopMember.id(authentication);
        cart.remove(userId, id);
        return cartOf(userId);
    }

    /** What the order form starts with: the kept address, whether consent is asked and the first installation date. */
    @GetMapping("/order-form")
    public OrderForm orderForm(Authentication authentication) {
        var userId = ShopMember.id(authentication);
        return new OrderForm(orders.savedAddress(userId).orElse(null), orders.consentNeeded(userId),
                orders.today().plusDays(1), orders.cardReady());
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse place(@RequestBody OrderRequest request, Authentication authentication,
                               @RequestHeader(name = RequestKeys.HEADER, required = false) String key) {
        var userId = ShopMember.id(authentication);
        // Only the order number is kept with the key (no address or phone); the order is read again for the answer.
        var placed = requestKeys.once(userId, key, "shop-order", PlacedOrder.class,
                () -> new PlacedOrder(orders.place(userId, request).getId()));
        return one(userId, placed.id());
    }

    /** What a request key keeps of a placed order. */
    record PlacedOrder(Long id) {
    }

    @GetMapping("/orders")
    public List<OrderResponse> mine(Authentication authentication) {
        return orders.mine(ShopMember.id(authentication)).stream().map(OrderResponse::of).toList();
    }

    @GetMapping("/orders/{id}")
    public OrderResponse order(@PathVariable Long id, Authentication authentication) {
        return one(ShopMember.id(authentication), id);
    }

    /** What can be asked back for the order (반품·교환·취소) and the requests so far. */
    @GetMapping("/orders/{id}/returns")
    public ReturnOptions returns(@PathVariable Long id, Authentication authentication) {
        return returns.options(ShopMember.id(authentication), id);
    }

    /** A 반품·교환 (received products) or 취소 (a paid order not sent yet) request; answers its number. */
    @PostMapping("/orders/{id}/returns")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Long> askReturn(@PathVariable Long id, @RequestBody ReturnRequest request,
                                       Authentication authentication) {
        return Map.of("id", returns.request(ShopMember.id(authentication), id, request).getId());
    }

    /** How the order is being sent: its steps, parcels (with the carrier's tracking page), visit and history. */
    @GetMapping("/orders/{id}/tracking")
    public OrderTracking tracking(@PathVariable Long id, Authentication authentication) {
        return tracking.of(ShopMember.id(authentication), id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping("/orders/{id}/cancel")
    public OrderResponse cancel(@PathVariable Long id, Authentication authentication) {
        var userId = ShopMember.id(authentication);
        orders.cancel(userId, id);
        return one(userId, id);
    }

    /** Where to send a bank transfer (empty until the shop sets it). */
    @GetMapping("/bank-account")
    public BankAccount bankAccount() {
        return new BankAccount(settings.get(ShopSettings.BANK_ACCOUNT, ""));
    }

    private OrderResponse one(Long userId, Long id) {
        return orders.mine(userId, id).map(OrderResponse::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private CartResponse cartOf(Long userId) {
        var lines = cart.lines(userId);
        var totals = pricing.totals(lines);
        return new CartResponse(lines, totals.goods(), totals.installation(), totals.shipping(), totals.freeShipping(),
                totals.freeShippingLeft(), totals.total());
    }

    /** {@code optionId}: one of the product's choices (needed when it has choices) or extras. */
    public record AddRequest(Long productId, Long optionId, Boolean install, Integer quantity) {
    }

    public record QuantityRequest(int quantity) {
    }

    /** The cart; {@code freeShippingLeft}: how much more makes shipping free (0 when it is, or the shop has none). */
    public record CartResponse(List<CartLine> lines, long goods, long installation, long shipping, boolean freeShipping,
                               long freeShippingLeft, long total) {
    }

    /** {@code cardReady}: card payment is on (otherwise only 무통장 입금). */
    public record OrderForm(Recipient savedAddress, boolean consentNeeded, LocalDate earliestInstallDate,
                            boolean cardReady) {
    }

    public record BankAccount(String account) {
    }
}
