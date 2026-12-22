package com.javaboard.shop.controller;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.service.ShopMemberCoupons;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 쿠폰존 (open to visitors, members take coupons there) and 내 쿠폰함 (members). */
@Controller
public class ShopCouponController {

    static final String ZONE = "/shop/coupons";

    private final ShopMemberCoupons coupons;

    public ShopCouponController(ShopMemberCoupons coupons) {
        this.coupons = coupons;
    }

    @GetMapping(ZONE)
    public String zone(@RequestParam(required = false) String taken, Authentication authentication, Model model) {
        var userId = ShopMember.signedIn(authentication) ? ShopMember.id(authentication) : null;
        model.addAttribute("coupons", coupons.zone(userId));
        model.addAttribute("taken", taken != null);
        return "shop/coupons";
    }

    @PostMapping(ZONE + "/{id}/take")
    public String take(@PathVariable Long id, Authentication authentication, RedirectAttributes redirect) {
        try {
            coupons.take(ShopMember.id(authentication), id);
        } catch (BusinessException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:" + ZONE;
        }
        return "redirect:" + ZONE + "?taken";
    }

    @GetMapping("/shop/my-coupons")
    public String mine(@RequestParam(required = false) String past, Authentication authentication, Model model) {
        model.addAttribute("box", coupons.box(ShopMember.id(authentication)));
        model.addAttribute("past", past != null);
        return "shop/my-coupons";
    }
}
