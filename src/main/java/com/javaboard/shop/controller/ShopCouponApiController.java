package com.javaboard.shop.controller;

import com.javaboard.shop.dto.CouponBox;
import com.javaboard.shop.dto.CouponChoice;
import com.javaboard.shop.dto.PricePreview;
import com.javaboard.shop.dto.ZoneCoupon;
import com.javaboard.shop.service.CouponPricing;
import com.javaboard.shop.service.ShopCart;
import com.javaboard.shop.service.ShopMemberCoupons;
import com.javaboard.shop.service.ShopPricing;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Coupons for the shop app: the coupon box, the coupon zone, and the coupons and totals of the order form. */
@RestController
@RequestMapping("/api/v1/shop")
public class ShopCouponApiController {

    private final ShopMemberCoupons coupons;
    private final ShopPricing pricing;
    private final ShopCart cart;

    public ShopCouponApiController(ShopMemberCoupons coupons, ShopPricing pricing, ShopCart cart) {
        this.coupons = coupons;
        this.pricing = pricing;
        this.cart = cart;
    }

    @GetMapping("/coupons")
    public CouponBox box(Authentication authentication) {
        return coupons.box(ShopMember.id(authentication));
    }

    @GetMapping("/coupon-zone")
    public List<ZoneCoupon> zone(Authentication authentication) {
        return coupons.zone(ShopMember.id(authentication));
    }

    @PostMapping("/coupon-zone/{id}/take")
    public CouponBox take(@PathVariable Long id, Authentication authentication) {
        var userId = ShopMember.id(authentication);
        coupons.take(userId, id);
        return coupons.box(userId);
    }

    /** The coupons each slot of the order form can take, with what each takes off there alone. */
    @GetMapping("/order-coupons")
    public CouponPricing.Options orderCoupons(@RequestParam(required = false) List<Long> lines,
                                              Authentication authentication) {
        var userId = ShopMember.id(authentication);
        return pricing.options(userId, cart.lines(userId, lines == null ? List.of() : lines));
    }

    /** The order's totals for a postcode and chosen coupons; nothing is saved. */
    @PostMapping("/order-price")
    public PricePreview price(@RequestBody PriceRequest request, Authentication authentication) {
        var userId = ShopMember.id(authentication);
        return pricing.preview(userId, cart.lines(userId, request.lines() == null ? List.of() : request.lines()),
                request.postcode(),
                request.coupons() == null ? CouponChoice.NONE : request.coupons());
    }

    /** The postcode, the chosen coupons and the cart lines ordered (none: the whole cart). */
    public record PriceRequest(String postcode, CouponChoice coupons, List<Long> lines) {
    }
}
