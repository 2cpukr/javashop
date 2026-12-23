package com.javaboard.shop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * An administrator's step on a request: the pickup carrier and invoice (받기, both optional), the refusal reason
 * (거절), or the refunded amount and whether the products go back to stock (환불 완료).
 */
public record ReturnDecision(
        Long carrierId,
        @Size(max = 50, message = "송장 번호는 50자까지입니다.") String invoice,
        @Size(max = 200, message = "거절 이유는 200자까지입니다.") String reason,
        @Min(value = 0, message = "환불 금액은 0원 이상입니다.") @Max(value = 1_000_000_000L, message = "환불 금액이 너무 큽니다.") Long amount,
        Boolean restock) {
}
