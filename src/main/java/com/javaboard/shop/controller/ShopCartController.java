package com.javaboard.shop.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import tools.jackson.databind.json.JsonMapper;

import com.javaboard.shop.service.ShopCart;
import com.javaboard.shop.service.ShopPricing;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The member's cart page and its buttons (members only: the site asks visitors to sign in first), and the visitor's
 * cart page ({@link #GUEST}): a visitor's cart is kept in their browser and moved into the member's cart after they
 * sign in ({@code /shop/cart/merge}, the cart page's script sends it).
 */
@Controller
public class ShopCartController {

    private final ShopCart cart;
    private final ShopPricing pricing;

    public ShopCartController(ShopCart cart, ShopPricing pricing) {
        this.cart = cart;
        this.pricing = pricing;
    }

    /** The visitor's cart page; its lines come from the browser (site-ui/shop/shop.js). */
    public static final String GUEST = "/shop/guest-cart";

    @GetMapping(GUEST)
    public String guest(Authentication authentication) {
        return ShopMember.signedIn(authentication) ? "redirect:/shop/cart" : "shop/guest-cart";
    }

    /** What the visitor put in the browser's cart, as JSON lines ({@code productId}, {@code optionId}, {@code install}, {@code quantity}). */
    @PostMapping("/shop/cart/merge")
    public String merge(@RequestParam(defaultValue = "[]") String lines, Authentication authentication) {
        List<ShopCart.GuestLine> guest;
        try {
            guest = List.of(JSON.readValue(lines, ShopCart.GuestLine[].class));
        } catch (RuntimeException unreadable) {
            guest = List.of();
        }
        cart.merge(ShopMember.id(authentication), guest);
        return "redirect:/shop/cart";
    }

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @GetMapping("/shop/cart")
    public String cart(Authentication authentication, Model model) {
        var lines = cart.lines(ShopMember.id(authentication));
        model.addAttribute("lines", lines);
        model.addAttribute("totals", pricing.totals(lines));
        model.addAttribute("orderable", !lines.isEmpty() && lines.stream().allMatch(line -> line.orderable()));
        return "shop/cart";
    }

    /**
     * "장바구니 담기" (to the cart) or "바로 구매" ({@code buy}: those lines alone, in those quantities, to the order form).
     * A product with options sends its picks ({@code pick}, "option id:quantity", {@link ShopCart#PRODUCT_ALONE} for the
     * product without a choice; from the product page's script) or, without the script, one choice ({@code optionId})
     * and one extra ({@code extraId}).
     */
    @PostMapping("/shop/cart")
    public String add(@RequestParam Long productId, @RequestParam(defaultValue = "false") boolean install,
                      @RequestParam(defaultValue = "1") int quantity, @RequestParam(defaultValue = "false") boolean buy,
                      @RequestParam(required = false) List<String> pick, @RequestParam(required = false) Long optionId,
                      @RequestParam(required = false) Long extraId, Authentication authentication) {
        var picks = new ArrayList<String>(pick == null ? List.of() : pick);
        if (picks.isEmpty() && (optionId != null || extraId != null)) {
            picks.add((optionId == null ? ShopCart.PRODUCT_ALONE : optionId) + ":" + quantity);
            if (extraId != null) {
                picks.add(extraId + ":1");
            }
        }
        var lines = cart.add(ShopMember.id(authentication), productId, install, quantity, picks, buy);
        if (!buy) {
            return "redirect:/shop/cart";
        }
        return "redirect:/shop/order?" + lines.stream().map(line -> "lines=" + line).collect(Collectors.joining("&"));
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
