package com.javaboard.shop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/** A parcel as the order dialog sends it: the carrier, the invoice number and the order's products in it. */
public record ShipmentRequest(
        @NotNull(message = "택배사를 골라 주세요.") Long carrierId,
        @NotBlank(message = "송장 번호를 입력해 주세요.") @Size(max = 50, message = "송장 번호는 50자까지입니다.")
        @Pattern(regexp = "[0-9A-Za-z-]+", message = "송장 번호는 숫자·영문·-로 입력해 주세요.") String invoice,
        List<Long> itemIds) {
}
