package com.javaboard.shop.dto;

import com.javaboard.shop.service.ShopImageSize;
import com.javaboard.shop.service.ShopImageStore;

/** A product's photo in the sizes its page uses: addresses of the little one, the big one and the uploaded file. */
public record ProductPhoto(String small, String medium, String original) {

    public static ProductPhoto of(String storedName) {
        return new ProductPhoto(ShopImageStore.url(storedName, ShopImageSize.SMALL),
                ShopImageStore.url(storedName, ShopImageSize.MEDIUM), ShopImageStore.url(storedName));
    }
}
