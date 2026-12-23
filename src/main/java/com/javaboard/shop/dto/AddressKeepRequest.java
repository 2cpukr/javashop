package com.javaboard.shop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Days to keep a finished order's recipient (name, phone, address) before it is masked. */
public record AddressKeepRequest(
        @NotNull(message = "보관 기간을 입력해 주세요.") @Min(value = 30, message = "보관 기간은 30일부터 1825일까지입니다.")
        @Max(value = 1825, message = "보관 기간은 30일부터 1825일까지입니다.") Integer days) {
}
