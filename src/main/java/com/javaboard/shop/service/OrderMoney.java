package com.javaboard.shop.service;

import com.javaboard.shop.service.pay.ShopPaymentSettings;
import org.springframework.stereotype.Component;

/**
 * What an order's money takes: the pricing (free shipping, coupons), the member's coupons, the deposit days and the
 * card payment settings.
 */
@Component
public record OrderMoney(ShopPricing pricing, ShopMemberCoupons coupons, ShopSettings settings,
                         ShopPaymentSettings payments) {

    /** Whether the order form offers card payment. */
    public boolean cardReady() {
        return payments.cardReady();
    }

    /** Minutes a card order waits for its payment before it is canceled. */
    public int cardWaitMinutes() {
        return payments.current().waitMinutes();
    }
}
