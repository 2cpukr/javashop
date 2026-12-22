package com.javaboard.shop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A carrier as the shop settings screen sends it; {@code trackingUrl} has {송장} where the invoice goes (empty: no link). */
public record CarrierRequest(
        @NotBlank(message = "택배사 이름을 입력해 주세요.") @Size(max = 50, message = "택배사 이름은 50자까지입니다.") String name,
        @Size(max = 300, message = "조회 주소는 300자까지입니다.") String trackingUrl) {
}
