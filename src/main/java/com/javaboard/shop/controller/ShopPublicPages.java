package com.javaboard.shop.controller;

import com.javaboard.shop.service.ShopImageStore;

import com.javaboard.security.SitePublicPages;
import org.springframework.stereotype.Component;

import java.util.List;

/** The shop's catalog and coupon zone are open to visitors (GET only): their pages and the app's catalog API. */
@Component
public class ShopPublicPages implements SitePublicPages {

    @Override
    public List<String> paths() {
        return List.of(ShopPageController.HOME, "/shop/items/*", ShopCouponController.ZONE, ShopCartController.GUEST,
                ShopReturnController.POLICY, ShopImageStore.URL_PREFIX + "*", ShopImageStore.URL_PREFIX + "*/*", ShopCatalogApiController.BASE + "/**");
    }
}
