package com.javaboard.shop.controller.admin;

import com.javaboard.controller.admin.AdminPage;
import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.service.ShopCategoryAdmin;
import org.springframework.http.MediaType;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** 분류: the categories in the order of the shop's category bar (▲▼), with their product counts. */
@AdminMenu(value = ShopAdminMenus.CATEGORIES, label = "분류", group = ShopAdminMenus.GROUP, order = 4,
        icon = ShopAdminMenus.CATEGORIES_ICON)
@AdminPage
public class ShopCategoryAdminPage {

    private final ShopCategoryAdmin categories;

    public ShopCategoryAdminPage(ShopCategoryAdmin categories) {
        this.categories = categories;
    }

    @GetMapping(value = "/admin/" + ShopAdminMenus.CATEGORIES, produces = MediaType.TEXT_HTML_VALUE)
    public String categories(Model model) {
        model.addAttribute("categories", categories.list());
        return "admin/shop/categories";
    }
}
