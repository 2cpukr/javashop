package com.javaboard.shop.controller;

import com.javaboard.controller.support.PublicImageResponses;
import com.javaboard.shop.service.ShopImageStore;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Product images for everyone ({@code /shop-images/<name>}, opened in {@link ShopPublicPages}). */
@Controller
public class ShopImageController {

    private final ShopImageStore store;

    public ShopImageController(ShopImageStore store) {
        this.store = store;
    }

    @GetMapping(ShopImageStore.URL_PREFIX + "{name}")
    public ResponseEntity<Resource> image(@PathVariable String name) {
        return PublicImageResponses.of(store, name);
    }
}
