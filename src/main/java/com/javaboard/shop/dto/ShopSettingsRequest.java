package com.javaboard.shop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The shop's settings screen: its name, the bank account for transfers, the days to pay, the free-shipping amount
 * (empty: none) and the sign-up coupon (on, won off, minimum order, days).
 */
public record ShopSettingsRequest(
        @NotBlank(message = "쇼핑몰 이름을 입력해 주세요.") @Size(max = 50, message = "쇼핑몰 이름은 50자까지입니다.") String name,
        @Size(max = 200, message = "입금 계좌는 200자까지입니다.") String bankAccount,
        @NotNull(message = "입금 기한을 입력해 주세요.") @Min(value = 1, message = "입금 기한은 1일부터 30일까지입니다.")
        @Max(value = 30, message = "입금 기한은 1일부터 30일까지입니다.") Integer depositDays,
        @Min(value = 1, message = "무료 배송 기준 금액은 1원 이상입니다.")
        @Max(value = 100_000_000, message = "무료 배송 기준 금액이 너무 큽니다.") Long freeShippingOver,
        Boolean signupCoupon,
        @Min(value = 1, message = "가입 쿠폰 할인 금액은 1원 이상입니다.")
        @Max(value = 10_000_000, message = "가입 쿠폰 할인 금액이 너무 큽니다.") Long signupAmount,
        @Min(value = 1, message = "가입 쿠폰 최소 주문 금액은 1원 이상입니다.")
        @Max(value = 100_000_000, message = "가입 쿠폰 최소 주문 금액이 너무 큽니다.") Long signupMinOrder,
        @Min(value = 1, message = "가입 쿠폰을 쓸 수 있는 날은 1일부터 365일까지입니다.")
        @Max(value = 365, message = "가입 쿠폰을 쓸 수 있는 날은 1일부터 365일까지입니다.") Integer signupDays) {

    /** The sign-up coupon's terms as the screen sent them. */
    public SignupTerms signupTerms() {
        return new SignupTerms(Boolean.TRUE.equals(signupCoupon), signupAmount, signupMinOrder, signupDays);
    }

    /** The sign-up coupon: on, won off, minimum order (null: none) and the days it can be used from sign-up. */
    public record SignupTerms(boolean on, Long amount, Long minOrder, Integer days) {
    }
}
