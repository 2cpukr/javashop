package com.javaboard.shop.controller.admin;

import com.javaboard.security.admin.AdminEntrance;
import org.springframework.stereotype.Component;

/**
 * The shop's own door to javaboard's admin area: {@code /shop-admin} (or {@code /<secret>/shop-admin}) shows only the
 * shop's menus ({@code shop-}), and those open only there. Accounts, the second sign-in step and permissions
 * are javaboard's; its log is the shop's own ({@code ShopModuleLogs}).
 */
@Component
public class ShopAdminEntrance implements AdminEntrance {

    public static final String PATH = "shop-admin";

    @Override
    public String path() {
        return PATH;
    }

    @Override
    public String menuPrefix() {
        return "shop-";
    }

    @Override
    public String label() {
        return "쇼핑몰 관리";
    }
}
