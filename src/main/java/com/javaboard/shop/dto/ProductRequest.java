package com.javaboard.shop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * A product as the shop's administrators save it. Prices are whole won; {@code installFee} counts only with
 * {@code installAvailable}. The description is the web editor's document ({@code contentDoc}, its text in
 * {@code content}); {@code photoIds} are the uploaded photos in order (the first one on lists); {@code options} its
 * choices and extras ({@code stock} counts only without choices).
 */
public record ProductRequest(
        Long categoryId,
        @NotBlank(message = "상품 이름을 입력해 주세요.") @Size(max = 200, message = "상품 이름은 200자까지입니다.") String name,
        @Size(max = MAX_DESCRIPTION, message = "설명은 20,000자까지입니다.") String content,
        String contentDoc,
        List<Long> photoIds,
        @NotNull(message = "가격을 입력해 주세요.") @Min(value = 0, message = "가격은 0원 이상입니다.")
        @Max(value = 10_000_000_000L, message = "가격이 너무 큽니다.") Long price,
        @Min(value = 0, message = "배송비는 0원 이상입니다.") @Max(value = 10_000_000L, message = "배송비가 너무 큽니다.") Long shippingFee,
        @Min(value = 0, message = "재고는 0개 이상입니다.") @Max(value = 1_000_000, message = "재고가 너무 많습니다.") Integer stock,
        boolean installAvailable,
        @Min(value = 0, message = "설치비는 0원 이상입니다.") @Max(value = 100_000_000L, message = "설치비가 너무 큽니다.") Long installFee,
        boolean visible,
        OptionsRequest options) {

    public static final int MAX_DESCRIPTION = 20_000;

    public long shippingFeeOrZero() {
        return shippingFee == null ? 0 : shippingFee;
    }

    public OptionsRequest optionsOrNone() {
        return options == null ? new OptionsRequest(null, null, null) : options;
    }

    public int stockOrZero() {
        return stock == null ? 0 : stock;
    }
}
