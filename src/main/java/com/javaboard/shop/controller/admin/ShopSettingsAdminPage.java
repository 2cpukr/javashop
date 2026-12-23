package com.javaboard.shop.controller.admin;

import com.javaboard.controller.admin.AdminPage;
import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.service.ShopSettingsAdmin;
import com.javaboard.shop.service.ShopCarriers;
import com.javaboard.shop.service.ShopFooter;
import com.javaboard.shop.service.ShopAddressRetention;
import com.javaboard.shop.service.ShopLogRetention;
import com.javaboard.shop.service.ShopReturnPolicy;
import com.javaboard.shop.service.pay.ShopPaymentSettings;
import com.javaboard.shop.service.ShopShippingRegions;
import org.springframework.http.MediaType;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 쇼핑몰 설정: the shop's name, the bank account for transfers, the days to pay, free shipping, the sign-up coupon and
 * the regions with an extra shipping fee (kept apart from site settings).
 */
@AdminMenu(value = ShopAdminMenus.SETTINGS, label = "쇼핑몰 설정", group = ShopAdminMenus.GROUP, order = 6,
        icon = ShopAdminMenus.SETTINGS_ICON)
@AdminPage
public class ShopSettingsAdminPage {

    private final ShopSettingsAdmin settings;
    private final ShopShippingRegions regions;
    private final ShopCarriers carriers;
    private final ShopFooter footer;
    private final ShopReturnPolicy returns;
    private final ShopPaymentSettings payment;
    private final ShopAddressRetention retention;
    private final ShopLogRetention logs;

    public ShopSettingsAdminPage(ShopSettingsAdmin settings, ShopShippingRegions regions, ShopCarriers carriers,
                                 ShopFooter footer, ShopReturnPolicy returns, ShopPaymentSettings payment,
                                 ShopAddressRetention retention, ShopLogRetention logs) {
        this.logs = logs;
        this.retention = retention;
        this.payment = payment;
        this.footer = footer;
        this.returns = returns;
        this.settings = settings;
        this.regions = regions;
        this.carriers = carriers;
    }

    @GetMapping(value = "/admin/" + ShopAdminMenus.SETTINGS, produces = MediaType.TEXT_HTML_VALUE)
    public String settings(Model model) {
        model.addAttribute("settings", settings.current());
        model.addAttribute("returnPolicy", returns.current());
        model.addAttribute("payment", payment.view());
        model.addAttribute("addressKeepDays", retention.keepDays());
        model.addAttribute("logYears", logs.years());
        model.addAttribute("regions", regions.list());
        model.addAttribute("carriers", carriers.list());
        model.addAttribute("footer", footer.current());
        return "admin/shop/settings";
    }
}
