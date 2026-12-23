package com.javaboard.shop.controller;

import com.javaboard.controller.support.PublicImageResponses;
import com.javaboard.shop.service.ShopImageCopies;
import com.javaboard.shop.service.ShopImageSize;
import com.javaboard.shop.service.ShopImageStore;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.time.Duration;

/**
 * Product images for everyone (opened in {@link ShopPublicPages}): as uploaded at {@code /shop-images/<name>}, and their
 * smaller copies at {@code /shop-images/<s or m>/<name>}.
 */
@Controller
public class ShopImageController {

    private final ShopImageStore store;
    private final ShopImageCopies copies;

    public ShopImageController(ShopImageStore store, ShopImageCopies copies) {
        this.store = store;
        this.copies = copies;
    }

    @GetMapping(ShopImageStore.URL_PREFIX + "{name}")
    public ResponseEntity<Resource> image(@PathVariable String name) {
        return PublicImageResponses.of(store, name);
    }

    /** A name's copy never changes, so it may be kept for a year; the uploaded image in its place only a minute. */
    @GetMapping(ShopImageStore.URL_PREFIX + "{size}/{name}")
    public ResponseEntity<Resource> copy(@PathVariable String size, @PathVariable String name) {
        return ShopImageSize.of(size).flatMap(wanted -> copies.shown(name, wanted))
                .map(image -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(image.mediaType()))
                        .cacheControl(image.lasting() ? CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable()
                                : CacheControl.maxAge(Duration.ofMinutes(1)))
                        .<Resource>body(new FileSystemResource(image.path())))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
