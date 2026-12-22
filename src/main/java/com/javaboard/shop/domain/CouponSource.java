package com.javaboard.shop.domain;

/** How a coupon reaches members. */
public enum CouponSource {
    /** The shop's administrators issued it to one member or to every member. */
    ISSUE,
    /** Put in the coupon zone (쿠폰존), where members take it. */
    ZONE,
    /** Put in each new member's coupon box when they sign up (쇼핑몰 설정). */
    SIGNUP
}
