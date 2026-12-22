package com.javaboard.shop.dto;

import java.time.LocalDate;
import java.util.List;

/** 내 쿠폰함: the coupons the member can use, and the last ones they used or let end. */
public record CouponBox(List<UsableCoupon> usable, List<Past> past) {

    /** A used or ended coupon: its name, product or category, discount, last day, and what it took off if used. */
    public record Past(String name, String appliesTo, String discountLabel, String discountShort, LocalDate endsOn,
                       boolean used, long discount) {
    }
}
