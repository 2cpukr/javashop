package com.javaboard.shop.controller;

import com.javaboard.shop.domain.ShopOrder;
import com.javaboard.shop.service.ShopFooter;
import com.javaboard.shop.service.ShopOrders;
import java.util.List;

import com.javaboard.shop.service.ShopCart;
import com.javaboard.shop.service.ShopCatalog;
import com.javaboard.shop.service.ShopSettings;
import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * What the shop's frame needs on every shop page: its name, the categories, sign-in, the cart's count, the member's
 * orders waiting for a deposit (the notice under the header and the count by "내 주문") and the footer.
 */
@ControllerAdvice(assignableTypes = {ShopPageController.class, ShopCartController.class, ShopOrderController.class,
        ShopCouponController.class, ShopReturnController.class, ShopPayController.class, ShopFeedbackController.class})
public class ShopFrameAdvice {

    private final ShopSettings settings;
    private final ShopCatalog catalog;
    private final ShopCart cart;
    private final ShopOrders orders;
    private final ShopFooter footer;

    public ShopFrameAdvice(ShopSettings settings, ShopCatalog catalog, ShopCart cart, ShopOrders orders,
                           ShopFooter footer) {
        this.settings = settings;
        this.catalog = catalog;
        this.cart = cart;
        this.orders = orders;
        this.footer = footer;
    }

    @ModelAttribute
    public void frame(Authentication authentication, Model model) {
        var signedIn = ShopMember.signedIn(authentication);
        model.addAttribute("shopName", settings.get(ShopSettings.NAME, ShopSettings.DEFAULT_NAME));
        model.addAttribute("categories", catalog.categories());
        model.addAttribute("signedIn", signedIn);
        model.addAttribute("cartCount", signedIn ? cart.count(ShopMember.id(authentication)) : 0);
        var waiting = signedIn ? orders.awaitingDeposit(ShopMember.id(authentication)) : List.<ShopOrder>of();
        model.addAttribute("depositWaiting", waiting);
        if (!waiting.isEmpty()) {
            model.addAttribute("bankAccount", settings.get(ShopSettings.BANK_ACCOUNT, ""));
        }
        model.addAttribute("footer", footer.view());
    }
}
