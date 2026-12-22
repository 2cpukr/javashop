package com.javaboard.shop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** A region with an extra shipping fee, as the shop settings screen sends it. */
public record ShippingRegionRequest(
        @NotBlank(message = "지역 이름을 입력해 주세요.") @Size(max = 50, message = "지역 이름은 50자까지입니다.") String name,
        @NotNull(message = "시작 우편번호를 입력해 주세요.") @Pattern(regexp = "[0-9]{5}", message = "우편번호는 숫자 5자리입니다.") String zipFrom,
        @NotNull(message = "끝 우편번호를 입력해 주세요.") @Pattern(regexp = "[0-9]{5}", message = "우편번호는 숫자 5자리입니다.") String zipTo,
        @NotNull(message = "추가 금액을 입력해 주세요.") @Min(value = 1, message = "추가 금액은 1원 이상입니다.")
        @Max(value = 1_000_000, message = "추가 금액은 1,000,000원까지입니다.") Long fee) {
}
