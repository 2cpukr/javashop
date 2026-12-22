package com.javaboard.shop.controller;

import com.javaboard.shop.service.ShopCart;
import com.javaboard.shop.service.ShopPricing;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** The member's cart page and its buttons (members only: the site asks visitors to sign in first). */
@Controller
public class ShopCartController {

    private final ShopCart cart;
    private final ShopPricing pricing;

    public ShopCartController(ShopCart cart, ShopPricing pricing) {
        this.cart = cart;
        this.pricing = pricing;
    }

    @GetMapping("/shop/cart")
    public String cart(Authentication authentication, Model model) {
        var lines = cart.lines(ShopMember.id(authentication));
        model.addAttribute("lines", lines);
        model.addAttribute("totals", pricing.totals(lines));
        model.addAttribute("orderable", !lines.isEmpty() && lines.stream().allMatch(line -> line.orderable()));
        return "shop/cart";
    }

    /** "장바구니 담기" (to the cart) or "바로 구매" ({@code buy}: straight to the order form). */
    @PostMapping("/shop/cart")
    public String add(@RequestParam Long productId, @RequestParam(defaultValue = "false") boolean install,
                      @RequestParam(defaultValue = "1") int quantity, @RequestParam(defaultValue = "false") boolean buy,
                      Authentication authentication) {
        cart.add(ShopMember.id(authentication), productId, install, quantity);
        return buy ? "redirect:/shop/order" : "redirect:/shop/cart";
    }

    @PostMapping("/shop/cart/{id}/quantity")
    public String quantity(@PathVariable Long id, @RequestParam int quantity, Authentication authentication) {
        cart.setQuantity(ShopMember.id(authentication), id, quantity);
        return "redirect:/shop/cart";
    }

    @PostMapping("/shop/cart/{id}/delete")
    public String remove(@PathVariable Long id, Authentication authentication) {
        cart.remove(ShopMember.id(authentication), id);
        return "redirect:/shop/cart";
    }
}
