package com.javaboard.shop.dto;

import java.time.LocalDate;

/**
 * A coupon in the administrators' list: what it takes off, who gets it ({@code member}: an id, "전체 회원" or
 * "가입한 회원"), its dates or days, its state, and how many members got and used it.
 */
public record AdminCouponRow(Long id, String source, String name, String kindLabel, String appliesTo,
                             String discountLabel, String condition, String member, LocalDate startsOn,
                             LocalDate endsOn, Integer validDays, String state, String stateColor, String imageUrl,
                             long got, long used) {
}
