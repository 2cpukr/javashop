package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.dto.CartLine;
import com.javaboard.shop.dto.CartTotals;
import com.javaboard.shop.dto.CouponChoice;
import com.javaboard.shop.dto.PricePreview;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * The money of a cart or an order form: totals with the shop's free shipping, the extra fee of the address's region and
 * what the member's coupons take off.
 */
@Service
@Transactional(readOnly = true)
public class ShopPricing {

    private final ShopSettings settings;
    private final ShopMemberCoupons coupons;
    private final ShopShippingRegions regions;

    public ShopPricing(ShopSettings settings, ShopMemberCoupons coupons, ShopShippingRegions regions) {
        this.settings = settings;
        this.coupons = coupons;
        this.regions = regions;
    }

    /** The cart's totals (no address yet, so no extra fee). */
    public CartTotals totals(List<CartLine> lines) {
        return CartTotals.of(lines, settings.freeShippingOver());
    }

    /** The totals sent to {@code postcode}, with its region's extra fee. */
    public CartTotals totals(List<CartLine> lines, String postcode) {
        return totals(lines).withExtra(regions.of(postcode));
    }

    /** The coupons the member can put in each slot of the order form. */
    public CouponPricing.Options options(Long userId, List<CartLine> lines) {
        return CouponPricing.options(lines, totals(lines), coupons.usable(userId));
    }

    /** The totals with the chosen coupons; refuses a coupon that cannot be used there. */
    public CouponPricing.Priced price(Long userId, List<CartLine> lines, String postcode, CouponChoice choice) {
        var totals = totals(lines, postcode);
        if (choice == null || choice.empty()) {
            return new CouponPricing.Priced(totals, java.util.Map.of());
        }
        return CouponPricing.price(lines, totals, coupons.usable(userId), choice);
    }

    /** The totals with the postcode and chosen coupons, nothing saved; coupons that cannot be used say why. */
    public PricePreview preview(Long userId, List<CartLine> lines, String postcode, CouponChoice choice) {
        try {
            return PricePreview.of(price(userId, lines, postcode, choice).totals(), null);
        } catch (BusinessException refused) {
            return PricePreview.of(totals(lines, postcode), refused.getMessage());
        }
    }
}
