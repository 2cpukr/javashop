package com.javaboard.shop.dto;

import com.javaboard.shop.domain.ShopCoupon;
import com.javaboard.shop.service.ShopImageSize;
import com.javaboard.shop.service.ShopImageStore;

import java.time.LocalDate;

/** A coupon in the coupon zone: what it is, until when it can be taken, its days once taken, and if it was taken. */
public record ZoneCoupon(Long id, String name, String kindLabel, String appliesTo, String discountLabel,
                         String discountShort, String terms, LocalDate takeUntil, int validDays, String image,
                         boolean taken) {

    public static ZoneCoupon of(ShopCoupon coupon, String targetName, boolean taken) {
        var discount = coupon.discount();
        var appliesTo = coupon.getKind().appliesTo(targetName);
        return new ZoneCoupon(coupon.getId(), coupon.getName(), coupon.getKind().label(), appliesTo, discount.label(),
                discount.shortLabel(), discount.terms(),
                coupon.getEndsOn(), coupon.getValidDays() == null ? 1 : coupon.getValidDays(),
                ShopImageStore.url(coupon.getImageName(), ShopImageSize.MEDIUM), taken);
    }
}
