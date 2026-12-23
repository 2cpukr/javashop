package com.javaboard.shop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The shop's 반품·교환·환불 rules: how many days after receiving a member may ask, the one-way return shipping (a
 * change of mind pays it both ways), where products go back, and the guide shown at /shop/returns-policy.
 */
public record ReturnPolicyRequest(
        @NotNull(message = "신청 기간을 입력해 주세요.") @Min(value = 1, message = "신청 기간은 1일부터 90일까지입니다.")
        @Max(value = 90, message = "신청 기간은 1일부터 90일까지입니다.") Integer days,
        @NotNull(message = "반품 배송비를 입력해 주세요.") @Min(value = 0, message = "반품 배송비는 0원 이상입니다.")
        @Max(value = 1_000_000, message = "반품 배송비가 너무 큽니다.") Long shipping,
        @Size(max = 200, message = "돌려보낼 주소는 200자까지입니다.") String address,
        @Size(max = 3000, message = "안내는 3000자까지입니다.") String guide) {
}
