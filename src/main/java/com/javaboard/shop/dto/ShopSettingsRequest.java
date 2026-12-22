package com.javaboard.shop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The shop's settings screen: its name, the bank account for transfers and the days to pay. */
public record ShopSettingsRequest(
        @NotBlank(message = "쇼핑몰 이름을 입력해 주세요.") @Size(max = 50, message = "쇼핑몰 이름은 50자까지입니다.") String name,
        @Size(max = 200, message = "입금 계좌는 200자까지입니다.") String bankAccount,
        @NotNull(message = "입금 기한을 입력해 주세요.") @Min(value = 1, message = "입금 기한은 1일부터 30일까지입니다.")
        @Max(value = 30, message = "입금 기한은 1일부터 30일까지입니다.") Integer depositDays) {
}
