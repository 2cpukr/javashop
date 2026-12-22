package com.javaboard.shop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * A coupon as the coupons screen sends it. {@code source} ISSUE (발행: one member by {@code username}, or every member
 * when it is empty) or ZONE (쿠폰존: {@code validDays} from taking it, with an optional picture {@code imageId}). The
 * discount ({@code kind} to {@code minOrder}) is set when it is made; a change keeps it and updates the name, the dates,
 * the days and the picture ({@code removeImage} takes it off).
 */
public record CouponRequest(
        String source,
        @NotBlank(message = "쿠폰 이름을 입력해 주세요.") @Size(max = 100, message = "쿠폰 이름은 100자까지입니다.") String name,
        String kind, Long targetId, Boolean rate,
        @Min(value = 1, message = "할인은 1 이상입니다.") @Max(value = 100_000_000, message = "할인 금액이 너무 큽니다.") Long amount,
        @Min(value = 1, message = "최대 할인 금액은 1원 이상입니다.") Long maxDiscount,
        Integer roundUnit,
        @Min(value = 1, message = "최소 주문 금액은 1원 이상입니다.") Long minOrder,
        @Size(max = 50) String username,
        LocalDate startsOn, LocalDate endsOn,
        @Min(value = 1, message = "쓸 수 있는 날은 1일 이상입니다.") @Max(value = 365, message = "쓸 수 있는 날은 365일까지입니다.") Integer validDays,
        Long imageId, Boolean removeImage) {
}
