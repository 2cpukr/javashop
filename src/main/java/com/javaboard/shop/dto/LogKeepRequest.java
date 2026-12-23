package com.javaboard.shop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Years each kind of the shop's log is kept ({@code ShopLogKind}). */
public record LogKeepRequest(
        @NotNull(message = "일반 로그 보관 기간을 입력해 주세요.") @Min(value = 1, message = "일반 로그는 1년부터 10년까지입니다.")
        @Max(value = 10, message = "일반 로그는 1년부터 10년까지입니다.") Integer general,
        @NotNull(message = "보안 로그 보관 기간을 입력해 주세요.") @Min(value = 2, message = "보안 로그는 2년부터 10년까지입니다.")
        @Max(value = 10, message = "보안 로그는 2년부터 10년까지입니다.") Integer security,
        @NotNull(message = "상거래 로그 보관 기간을 입력해 주세요.") @Min(value = 6, message = "상거래 로그는 6년부터 10년까지입니다.")
        @Max(value = 10, message = "상거래 로그는 6년부터 10년까지입니다.") Integer commerce) {
}
