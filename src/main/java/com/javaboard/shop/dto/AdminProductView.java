package com.javaboard.shop.dto;

import com.javaboard.shop.domain.ShopProduct;

/** One product as its admin edit page fills the form (the description goes to the editor apart). */
public record AdminProductView(Long id, Long categoryId, String name, long price, long shippingFee, int stock,
                               boolean installAvailable, long installFee, boolean visible) {

    public static AdminProductView of(ShopProduct product) {
        return new AdminProductView(product.getId(), product.getCategoryId(), product.getName(), product.getPrice(),
                product.getShippingFee(), product.getStock(), product.isInstallAvailable(), product.getInstallFee(),
                product.isVisible());
    }
}
