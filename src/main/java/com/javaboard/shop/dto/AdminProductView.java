package com.javaboard.shop.dto;

import com.javaboard.shop.domain.ShopProduct;

/** One product with its description, to fill the administrators' edit dialog. */
public record AdminProductView(Long id, Long categoryId, String name, String description, long price, long shippingFee,
                               int stock, boolean installAvailable, long installFee, boolean visible) {

    public static AdminProductView of(ShopProduct product) {
        return new AdminProductView(product.getId(), product.getCategoryId(), product.getName(), product.getDescription(),
                product.getPrice(), product.getShippingFee(), product.getStock(), product.isInstallAvailable(),
                product.getInstallFee(), product.isVisible());
    }
}
