package com.javaboard.shop.dto;

/** A product in the administrators' list (hidden ones too), without its description. */
public record AdminProductRow(Long id, Long categoryId, String name, long price, long shippingFee, int stock,
                              boolean installAvailable, long installFee, boolean visible) {
}
