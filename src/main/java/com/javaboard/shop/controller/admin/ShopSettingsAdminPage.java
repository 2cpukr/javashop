package com.javaboard.shop.controller.admin;

import com.javaboard.controller.admin.AdminPage;
import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.service.ShopSettingsAdmin;
import org.springframework.http.MediaType;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** 쇼핑몰 설정: the shop's name, the bank account for transfers and the days to pay (kept apart from site settings). */
@AdminMenu(value = ShopAdminMenus.SETTINGS, label = "쇼핑몰 설정", group = ShopAdminMenus.GROUP, order = 4,
        icon = ShopAdminMenus.SETTINGS_ICON)
@AdminPage
public class ShopSettingsAdminPage {

    private final ShopSettingsAdmin settings;

    public ShopSettingsAdminPage(ShopSettingsAdmin settings) {
        this.settings = settings;
    }

    @GetMapping(value = "/admin/" + ShopAdminMenus.SETTINGS, produces = MediaType.TEXT_HTML_VALUE)
    public String settings(Model model) {
        model.addAttribute("settings", settings.current());
        return "admin/shop/settings";
    }
}
