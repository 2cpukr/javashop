package com.javaboard.shop.controller;

import com.javaboard.shop.service.ShopImageStore;

import com.javaboard.security.SitePublicPages;
import org.springframework.stereotype.Component;

import java.util.List;

/** The shop's catalog is open to visitors (GET only): its pages and the app's catalog API. */
@Component
public class ShopPublicPages implements SitePublicPages {

    @Override
    public List<String> paths() {
        return List.of(ShopPageController.HOME, "/shop/items/*", ShopImageStore.URL_PREFIX + "*", ShopCatalogApiController.BASE + "/**");
    }
}
