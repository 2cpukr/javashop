package com.javaboard.shop.dto;

import com.javaboard.shop.service.ShopImageStore;

/** A cart line with what the cart and the order need of its product. */
public record CartLine(Long id, Long productId, Long categoryId, String name, long price, boolean install, long installFee, int quantity,
                       long shippingFee, int stock, boolean available, String photo) {

    /** From a query: {@code coverImage} is the product's first photo's stored name (null without photos). */
    public CartLine(Long id, Long productId, Long categoryId, String name, long price, boolean install, long installFee,
                    int quantity, long shippingFee, int stock, boolean available, String coverImage, boolean fromQuery) {
        this(id, productId, categoryId, name, price, install, installFee, quantity, shippingFee, stock, available,
                ShopImageStore.url(coverImage));
    }

    public long goods() {
        return price * quantity;
    }

    public long installation() {
        return install ? installFee * quantity : 0;
    }

    /** Whether it can still be ordered: shown, with installation still offered if chosen, and enough in stock. */
    public boolean orderable() {
        return available && stock >= quantity;
    }
}
