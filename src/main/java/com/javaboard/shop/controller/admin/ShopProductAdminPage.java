package com.javaboard.shop.controller.admin;

import com.javaboard.controller.admin.AdminListPage;
import com.javaboard.controller.admin.AdminPage;
import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.service.ShopProductAdmin;
import java.util.Optional;
import org.springframework.http.MediaType;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

/** 상품: every product (hidden ones too) by category and name, and the page that adds or edits one. */
@AdminMenu(value = ShopAdminMenus.PRODUCTS, label = "상품", group = ShopAdminMenus.GROUP, order = 2,
        icon = ShopAdminMenus.PRODUCTS_ICON)
@AdminPage
public class ShopProductAdminPage {

    private final ShopProductAdmin products;
    private final ShopCategoryRepository categories;

    public ShopProductAdminPage(ShopProductAdmin products, ShopCategoryRepository categories) {
        this.products = products;
        this.categories = categories;
    }

    @GetMapping(value = "/admin/" + ShopAdminMenus.PRODUCTS, produces = MediaType.TEXT_HTML_VALUE)
    public String products(@RequestParam(required = false) Long categoryId, @RequestParam(required = false) String q,
                           @RequestParam(defaultValue = "1") int page, Model model) {
        var search = q == null ? "" : q.strip();
        AdminListPage.show(model, "products", page, number -> products.list(categoryId, search, number));
        var items = categories.findItems();
        model.addAttribute("categories", items);
        model.addAttribute("categoryNames", items.stream().collect(java.util.stream.Collectors.toMap(
                item -> item.id(), item -> item.name())));
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("q", search);
        model.addAttribute("listUrl", UriComponentsBuilder.fromPath("/admin/" + ShopAdminMenus.PRODUCTS)
                .queryParamIfPresent("categoryId", Optional.ofNullable(categoryId))
                .queryParamIfPresent("q", Optional.of(search).filter(value -> !value.isEmpty()))
                .build().toUriString());
        return "admin/shop/products";
    }

    @GetMapping(value = "/admin/" + ShopAdminMenus.PRODUCTS + "/new", produces = MediaType.TEXT_HTML_VALUE)
    public String add(Model model) {
        return edit(null, model);
    }

    @GetMapping(value = "/admin/" + ShopAdminMenus.PRODUCTS + "/{id}", produces = MediaType.TEXT_HTML_VALUE)
    public String edit(@PathVariable Long id, Model model) {
        model.addAttribute("edit", products.edit(id));
        model.addAttribute("categories", categories.findItems());
        model.addAttribute("maxPhotos", com.javaboard.shop.service.ShopImages.MAX_PHOTOS);
        return "admin/shop/product-edit";
    }
}
