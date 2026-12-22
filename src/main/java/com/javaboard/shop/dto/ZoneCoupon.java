package com.javaboard.shop.dto;

import com.javaboard.shop.domain.CouponDiscount;
import com.javaboard.shop.domain.ShopCoupon;
import com.javaboard.shop.service.ShopImageStore;

import java.time.LocalDate;

/** A coupon in the coupon zone: what it is, until when it can be taken, its days once taken, and if it was taken. */
public record ZoneCoupon(Long id, String name, String kindLabel, String appliesTo, String discountLabel, String condition,
                         LocalDate takeUntil, int validDays, String image, boolean taken) {

    public static ZoneCoupon of(ShopCoupon coupon, String targetName, boolean taken) {
        var discount = coupon.discount();
        var appliesTo = switch (coupon.getKind()) {
            case PRODUCT, CATEGORY -> targetName == null ? coupon.getKind().label() : targetName;
            case ORDER -> "주문 금액";
            case SHIPPING -> "배송비";
            case INSTALL -> "설치비";
        };
        return new ZoneCoupon(coupon.getId(), coupon.getName(), coupon.getKind().label(), appliesTo, discount.label(),
                discount.minOrder() == null ? "" : CouponDiscount.won(discount.minOrder()) + " 이상 주문",
                coupon.getEndsOn(), coupon.getValidDays() == null ? 1 : coupon.getValidDays(),
                ShopImageStore.url(coupon.getImageName()), taken);
    }
}
