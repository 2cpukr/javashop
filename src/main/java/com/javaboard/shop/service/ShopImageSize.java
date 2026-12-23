package com.javaboard.shop.service;

import com.javaboard.service.attachment.AttachmentStore;

import java.util.Arrays;
import java.util.Optional;

/** The sizes product images are shown in besides the uploaded one: {@code /shop-images/<key>/<name>}. */
public enum ShopImageSize {
    /** Cards, the cart and the little photos under the big one. */
    SMALL("s", AttachmentStore.SMALL_WIDTH),
    /** A product page's big photo and its description. */
    MEDIUM("m", 1000);

    private final String key;
    private final int width;

    ShopImageSize(String key, int width) {
        this.key = key;
        this.width = width;
    }

    public String key() {
        return key;
    }

    public int width() {
        return width;
    }

    public static Optional<ShopImageSize> of(String key) {
        return Arrays.stream(values()).filter(size -> size.key.equals(key)).findFirst();
    }
}
