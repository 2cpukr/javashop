package com.javaboard.shop.dto;

import com.javaboard.shop.domain.ShopProduct;

/** One product as its page and the app show it. */
public record ProductDetail(Long id, Long categoryId, String name, String description, long price, long shippingFee,
                            int stock, boolean soldOut, boolean installAvailable, long installFee) {

    public static ProductDetail of(ShopProduct product) {
        return new ProductDetail(product.getId(), product.getCategoryId(), product.getName(), product.getDescription(),
                product.getPrice(), product.getShippingFee(), product.getStock(), product.isSoldOut(),
                product.isInstallAvailable(), product.getInstallFee());
    }
}
