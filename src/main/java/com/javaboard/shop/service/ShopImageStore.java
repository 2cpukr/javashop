package com.javaboard.shop.service;

import com.javaboard.service.storage.PublicImageStore;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

/**
 * The shop's product images (photos and description images): files checked by content, in
 * {@code javashop.image.upload-dir} (default {@code ./data/shop-images}) up to {@code javashop.image.max-size}
 * (default 5MB), served to everyone at {@code /shop-images/<name>}.
 */
@Component
public class ShopImageStore extends PublicImageStore {

    public static final String URL_PREFIX = "/shop-images/";

    public ShopImageStore(@Value("${javashop.image.upload-dir:./data/shop-images}") Path directory,
                          @Value("${javashop.image.max-size:5MB}") DataSize maxSize) {
        super(directory, maxSize, URL_PREFIX);
    }

    public static String url(String storedName) {
        return storedName == null ? null : URL_PREFIX + storedName;
    }
}
