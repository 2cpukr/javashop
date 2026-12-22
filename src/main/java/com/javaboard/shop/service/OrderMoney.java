package com.javaboard.shop.service;

import org.springframework.stereotype.Component;

/** What an order's money takes: the pricing (free shipping, coupons), the member's coupons and the deposit days. */
@Component
public record OrderMoney(ShopPricing pricing, ShopMemberCoupons coupons, ShopSettings settings) {
}
