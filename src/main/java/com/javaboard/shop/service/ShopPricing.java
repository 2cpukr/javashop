package com.javaboard.shop.service;

import com.javaboard.shop.dto.CartLine;
import com.javaboard.shop.dto.CartTotals;
import com.javaboard.shop.dto.CouponChoice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** The money of a cart or an order form: totals with the shop's free shipping, and what the member's coupons take off. */
@Service
@Transactional(readOnly = true)
public class ShopPricing {

    private final ShopSettings settings;
    private final ShopMemberCoupons coupons;

    public ShopPricing(ShopSettings settings, ShopMemberCoupons coupons) {
        this.settings = settings;
        this.coupons = coupons;
    }

    public CartTotals totals(List<CartLine> lines) {
        return CartTotals.of(lines, settings.freeShippingOver());
    }

    /** The coupons the member can put in each slot of the order form. */
    public CouponPricing.Options options(Long userId, List<CartLine> lines) {
        return CouponPricing.options(lines, totals(lines), coupons.usable(userId));
    }

    /** The totals with the chosen coupons; refuses a coupon that cannot be used there. */
    public CouponPricing.Priced price(Long userId, List<CartLine> lines, CouponChoice choice) {
        var totals = totals(lines);
        if (choice == null || choice.empty()) {
            return new CouponPricing.Priced(totals, java.util.Map.of());
        }
        return CouponPricing.price(lines, totals, coupons.usable(userId), choice);
    }
}
