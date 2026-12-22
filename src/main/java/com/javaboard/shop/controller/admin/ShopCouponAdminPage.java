package com.javaboard.shop.controller.admin;

import com.javaboard.controller.admin.AdminListPage;
import com.javaboard.controller.admin.AdminPage;
import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.service.CouponTargets;
import com.javaboard.shop.service.ShopCouponAdmin;
import com.javaboard.shop.service.ShopImages;
import org.springframework.http.MediaType;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Optional;

/** 쿠폰: coupons issued to members (with the sign-up coupons) and the coupon zone ({@code tab=zone}). */
@AdminMenu(value = ShopAdminMenus.COUPONS, label = "쿠폰", group = ShopAdminMenus.GROUP, order = 2,
        icon = ShopAdminMenus.COUPONS_ICON)
@AdminPage
public class ShopCouponAdminPage {

    private final ShopCouponAdmin coupons;
    private final CouponTargets targets;
    private final ShopImages images;

    public ShopCouponAdminPage(ShopCouponAdmin coupons, CouponTargets targets, ShopImages images) {
        this.coupons = coupons;
        this.targets = targets;
        this.images = images;
    }

    @GetMapping(value = "/admin/" + ShopAdminMenus.COUPONS, produces = MediaType.TEXT_HTML_VALUE)
    public String coupons(@RequestParam(required = false) String tab, @RequestParam(required = false) String q,
                          @RequestParam(defaultValue = "1") int page, Model model) {
        var zone = "zone".equals(tab);
        var query = q == null ? "" : q.strip();
        AdminListPage.show(model, "coupons", page, number -> coupons.list(zone, query, number));
        model.addAttribute("zone", zone);
        model.addAttribute("q", query);
        model.addAttribute("products", targets.productChoices());
        model.addAttribute("categories", targets.categoryChoices());
        model.addAttribute("imageMaxBytes", images.maxBytes());
        model.addAttribute("listUrl", UriComponentsBuilder.fromPath("/admin/" + ShopAdminMenus.COUPONS)
                .queryParamIfPresent("tab", Optional.of("zone").filter(value -> zone))
                .queryParamIfPresent("q", Optional.of(query).filter(value -> !value.isEmpty()))
                .build().toUriString());
        return "admin/shop/coupons";
    }
}
