package com.javaboard.shop.dto;

/** The order form's totals in won, and why the chosen coupons cannot be used (null when they can). */
public record PricePreview(long goods, long installation, long shipping, boolean freeShipping, long extraShipping,
                           String extraRegion, long discount, long total, String error) {

    public static PricePreview of(CartTotals totals, String error) {
        return new PricePreview(totals.goods(), totals.installation(), totals.shipping(), totals.freeShipping(),
                totals.extraShipping(), totals.extra().region(), totals.discount(), totals.total(), error);
    }
}
