package com.javaboard.shop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Card payment through 토스페이먼츠: whether the order form offers it, the client key (public; the secret key is only
 * in the server's environment) and the minutes a card order waits for its payment before it is canceled.
 */
public record PaymentSettingsRequest(
        boolean enabled,
        @Size(max = 200, message = "클라이언트 키가 너무 깁니다.") String clientKey,
        @NotNull(message = "결제 기다리는 시간을 입력해 주세요.") @Min(value = 10, message = "결제 기다리는 시간은 10분부터 1440분까지입니다.")
        @Max(value = 1440, message = "결제 기다리는 시간은 10분부터 1440분까지입니다.") Integer waitMinutes) {
}
