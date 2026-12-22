package com.javaboard.shop.dto;

import com.javaboard.shop.domain.ShopProduct;
import java.util.List;

/**
 * One product as its page and the app show it: {@code description} is plain text, {@code descriptionHtml} the web
 * editor's description as the site writes it (null for a plain text one), {@code photos} in order.
 */
public record ProductDetail(Long id, Long categoryId, String name, String description, String descriptionHtml,
                            List<String> photos, long price, long shippingFee, int stock, boolean soldOut,
                            boolean installAvailable, long installFee) {

    public static ProductDetail of(ShopProduct product, String descriptionHtml, List<String> photos) {
        return new ProductDetail(product.getId(), product.getCategoryId(), product.getName(), product.getDescription(),
                descriptionHtml, photos, product.getPrice(), product.getShippingFee(), product.getStock(),
                product.isSoldOut(), product.isInstallAvailable(), product.getInstallFee());
    }
}
