package com.javaboard.shop.dto;

import com.javaboard.shop.service.ShopImageSize;
import com.javaboard.shop.service.ShopImageStore;

/** One product in a list: what a card shows, without the description. */
public record ProductCard(Long id, Long categoryId, String name, long price, long shippingFee, int stock,
                          boolean installAvailable, String photo) {

    /** From a query: {@code coverImage} is the first photo's stored name (null without photos), {@code photo} its small copy's address. */
    public ProductCard(Long id, Long categoryId, String name, long price, long shippingFee, int stock,
                       boolean installAvailable, String coverImage, boolean fromQuery) {
        this(id, categoryId, name, price, shippingFee, stock, installAvailable,
                ShopImageStore.url(coverImage, ShopImageSize.SMALL));
    }

    public boolean soldOut() {
        return stock <= 0;
    }
}
