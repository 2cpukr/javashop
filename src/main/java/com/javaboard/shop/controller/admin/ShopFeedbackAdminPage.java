package com.javaboard.shop.controller.admin;

import com.javaboard.controller.admin.AdminListPage;
import com.javaboard.controller.admin.AdminPage;
import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.service.ShopFeedbackAdmin;
import org.springframework.http.MediaType;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

/** 상품 후기·문의: questions waiting for an answer, every question, reviews and hidden reviews. */
@AdminMenu(value = ShopAdminMenus.REVIEWS, label = "상품 후기·문의", group = ShopAdminMenus.GROUP, order = 5,
        icon = ShopAdminMenus.REVIEWS_ICON)
@AdminPage
public class ShopFeedbackAdminPage {

    private final ShopFeedbackAdmin feedback;

    public ShopFeedbackAdminPage(ShopFeedbackAdmin feedback) {
        this.feedback = feedback;
    }

    @GetMapping(value = "/admin/" + ShopAdminMenus.REVIEWS, produces = MediaType.TEXT_HTML_VALUE)
    public String page(@RequestParam(required = false) String tab, @RequestParam(defaultValue = "1") int page,
                       Model model) {
        var shown = ShopFeedbackAdmin.Tab.of(tab);
        AdminListPage.show(model, "rows", page, number -> feedback.list(shown, number));
        model.addAttribute("tab", shown);
        model.addAttribute("tabs", ShopFeedbackAdmin.Tab.values());
        model.addAttribute("waiting", feedback.waiting());
        model.addAttribute("listUrl", UriComponentsBuilder.fromPath("/admin/" + ShopAdminMenus.REVIEWS)
                .queryParam("tab", shown.key()).toUriString());
        return "admin/shop/reviews";
    }
}
