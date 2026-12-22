package com.javaboard.shop.controller;

import com.javaboard.shop.service.ShopCart;
import com.javaboard.shop.service.ShopCatalog;
import com.javaboard.shop.service.ShopSettings;
import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** What the shop's header needs on every shop page: its name, the categories, sign-in and the cart's count. */
@ControllerAdvice(assignableTypes = {ShopPageController.class, ShopCartController.class, ShopOrderController.class,
        ShopCouponController.class})
public class ShopFrameAdvice {

    private final ShopSettings settings;
    private final ShopCatalog catalog;
    private final ShopCart cart;

    public ShopFrameAdvice(ShopSettings settings, ShopCatalog catalog, ShopCart cart) {
        this.settings = settings;
        this.catalog = catalog;
        this.cart = cart;
    }

    @ModelAttribute
    public void frame(Authentication authentication, Model model) {
        var signedIn = ShopMember.signedIn(authentication);
        model.addAttribute("shopName", settings.get(ShopSettings.NAME, ShopSettings.DEFAULT_NAME));
        model.addAttribute("categories", catalog.categories());
        model.addAttribute("signedIn", signedIn);
        model.addAttribute("cartCount", signedIn ? cart.count(ShopMember.id(authentication)) : 0);
    }
}
