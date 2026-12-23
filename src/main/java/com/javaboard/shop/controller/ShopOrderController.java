package com.javaboard.shop.controller;

import com.javaboard.shop.domain.CashReceipt;
import jakarta.servlet.http.HttpServletResponse;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.domain.Recipient;
import com.javaboard.shop.dto.CartLine;
import com.javaboard.shop.dto.CartTotals;
import com.javaboard.shop.dto.CouponChoice;
import com.javaboard.shop.dto.PricePreview;
import com.javaboard.shop.dto.OrderRequest;
import com.javaboard.shop.service.ShopCart;
import com.javaboard.shop.service.ShopOrders;
import com.javaboard.shop.service.ShopOrderTracking;
import com.javaboard.shop.service.ShopReturns;
import com.javaboard.shop.service.ShopReviews;
import com.javaboard.shop.service.ShopPricing;
import com.javaboard.shop.service.ShopSettings;
import com.javaboard.shop.service.pay.ShopCardPayments;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

/**
 * The order form (with its coupons and the price as the address and coupons change), placing an order (bank transfer,
 * or card: then on to the pay page),
 * "내 주문" and canceling an unpaid order. Members only.
 */
@Controller
public class ShopOrderController {

    private final ShopCart cart;
    private final ShopOrders orders;
    private final ShopSettings settings;
    private final ShopPricing pricing;
    private final ShopOrderTracking tracking;
    private final ShopReturns returns;
    private final ShopCardPayments cards;
    private final ShopReviews reviews;

    public ShopOrderController(ShopCart cart, ShopOrders orders, ShopSettings settings, ShopPricing pricing,
                               ShopOrderTracking tracking, ShopReturns returns, ShopCardPayments cards,
                               ShopReviews reviews) {
        this.cards = cards;
        this.reviews = reviews;
        this.tracking = tracking;
        this.returns = returns;
        this.cart = cart;
        this.orders = orders;
        this.settings = settings;
        this.pricing = pricing;
    }

    /** The order form of the chosen cart lines ({@code lines}; none: the whole cart). */
    @GetMapping("/shop/order")
    public String form(@RequestParam(required = false) List<Long> lines, Authentication authentication,
                       HttpServletResponse response, Model model) {
        var userId = ShopMember.id(authentication);
        var saved = orders.savedAddress(userId).orElse(new Recipient("", "", "", "", ""));
        var request = new OrderRequest(saved.name(), saved.phone(), saved.postcode(), saved.address1(), saved.address2(),
                null, null, saved.name(), true, false, CouponChoice.NONE, lines, null, null,
                orders.cardReady() ? "CARD" : null);
        return showForm(userId, request, null, response, model);
    }

    @PostMapping("/shop/orders")
    public String place(@RequestParam(required = false) String name, @RequestParam(required = false) String phone,
                        @RequestParam(required = false) String postcode, @RequestParam(required = false) String address1,
                        @RequestParam(required = false) String address2,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate installDate,
                        @RequestParam(required = false) String installRequest,
                        @RequestParam(required = false) String depositorName,
                        @RequestParam(defaultValue = "false") boolean keepAddress,
                        @RequestParam(defaultValue = "false") boolean agree,
                        @RequestParam(required = false) List<String> lineCoupon,
                        @RequestParam(required = false) Long orderCoupon,
                        @RequestParam(required = false) Long shippingCoupon,
                        @RequestParam(required = false) Long installCoupon,
                        @RequestParam(required = false) List<Long> lines,
                        @RequestParam(required = false) String cashReceipt,
                        @RequestParam(required = false) String cashReceiptNumber,
                        @RequestParam(required = false) String payment,
                        Authentication authentication, HttpServletResponse response, Model model) {
        var userId = ShopMember.id(authentication);
        var request = new OrderRequest(name, phone, postcode, address1, address2, installDate, installRequest,
                depositorName, keepAddress, agree,
                CouponChoice.ofForm(lineCoupon, orderCoupon, shippingCoupon, installCoupon), lines, cashReceipt,
                cashReceiptNumber, payment);
        try {
            var order = orders.place(userId, request);
            return order.card() ? "redirect:/shop/orders/" + order.getId() + "/pay"
                    : "redirect:/shop/orders/" + order.getId() + "?placed";
        } catch (BusinessException refused) {
            return showForm(userId, request, refused.getMessage(), response, model);
        }
    }

    /** The order form's totals as the postcode and coupons change (the form posts itself here; nothing is saved). */
    @PostMapping("/shop/order/price")
    @ResponseBody
    public PricePreview price(@RequestParam(required = false) String postcode,
                              @RequestParam(required = false) List<String> lineCoupon,
                              @RequestParam(required = false) Long orderCoupon,
                              @RequestParam(required = false) Long shippingCoupon,
                              @RequestParam(required = false) Long installCoupon,
                              @RequestParam(required = false) List<Long> lines, Authentication authentication) {
        var userId = ShopMember.id(authentication);
        return pricing.preview(userId, cart.lines(userId, lines == null ? List.of() : lines), postcode,
                CouponChoice.ofForm(lineCoupon, orderCoupon, shippingCoupon, installCoupon));
    }

    @GetMapping("/shop/orders")
    public String mine(Authentication authentication, Model model) {
        model.addAttribute("orders", orders.mine(ShopMember.id(authentication)));
        return "shop/orders";
    }

    @GetMapping("/shop/orders/{id}")
    public String one(@PathVariable Long id, @RequestParam(required = false) String placed,
                      @RequestParam(required = false) Long review, Authentication authentication, Model model) {
        var userId = ShopMember.id(authentication);
        var view = orders.mine(userId, id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("view", view);
        model.addAttribute("tracking", tracking.of(userId, id).orElseThrow());
        model.addAttribute("returns", returns.options(userId, id));
        model.addAttribute("placed", placed != null);
        model.addAttribute("bankAccount", settings.get(ShopSettings.BANK_ACCOUNT, ""));
        model.addAttribute("payment", view.order().card() ? cards.info(id).orElse(null) : null);
        var reviewable = reviews.reviewable(userId, id);
        model.addAttribute("reviewable", reviewable);
        model.addAttribute("reviewing", reviewable.stream().filter(item -> item.itemId().equals(review)).findFirst()
                .orElse(null));
        return "shop/order-detail";
    }

    @PostMapping("/shop/orders/{id}/cancel")
    public String cancel(@PathVariable Long id, Authentication authentication) {
        orders.cancel(ShopMember.id(authentication), id);
        return "redirect:/shop/orders/" + id;
    }

    private String showForm(Long userId, OrderRequest request, String error, HttpServletResponse response,
                            Model model) {
        var lines = cart.lines(userId, request.lines());
        if (lines.isEmpty()) {
            return "redirect:/shop/cart";
        }
        PostcodeSearch.allow(response);
        model.addAttribute("chosenLines", request.lines());
        model.addAttribute("receipts", CashReceipt.values());
        model.addAttribute("cardReady", orders.cardReady());
        model.addAttribute("lines", lines);
        var priced = priceOrNot(userId, lines, request);
        model.addAttribute("totals", priced);
        model.addAttribute("coupons", pricing.options(userId, lines));
        model.addAttribute("chosen", request.coupons());
        model.addAttribute("installation", lines.stream().anyMatch(CartLine::install));
        model.addAttribute("consentNeeded", orders.consentNeeded(userId));
        model.addAttribute("earliestInstall", orders.today().plusDays(1));
        model.addAttribute("form", request);
        model.addAttribute("error", error);
        return "shop/order";
    }

    /** The form's totals with its coupons; without them when they cannot be used (the error already says why). */
    private CartTotals priceOrNot(Long userId, List<CartLine> lines, OrderRequest request) {
        try {
            return pricing.price(userId, lines, request.postcode(), request.coupons()).totals();
        } catch (BusinessException refused) {
            return pricing.totals(lines, request.postcode());
        }
    }
}
