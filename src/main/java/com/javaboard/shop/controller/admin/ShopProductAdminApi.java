package com.javaboard.shop.controller.admin;

import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.dto.AdminProductView;
import com.javaboard.shop.dto.ProductRequest;
import com.javaboard.shop.service.ShopProductAdmin;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The products screen's API: one product to edit, adding and saving (audited). Products are hidden, not deleted. */
@AdminMenu(ShopAdminMenus.PRODUCTS)
@RestController
@RequestMapping("/api/admin/shop/products")
public class ShopProductAdminApi {

    private final ShopProductAdmin products;

    public ShopProductAdminApi(ShopProductAdmin products) {
        this.products = products;
    }

    @GetMapping("/{id}")
    public AdminProductView get(@PathVariable Long id) {
        return products.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminProductView create(@Valid @RequestBody ProductRequest body) {
        return products.create(body);
    }

    @PutMapping("/{id}")
    public AdminProductView update(@PathVariable Long id, @Valid @RequestBody ProductRequest body) {
        return products.update(id, body);
    }
}
