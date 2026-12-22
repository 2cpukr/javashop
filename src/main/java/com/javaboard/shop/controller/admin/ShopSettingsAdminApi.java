package com.javaboard.shop.controller.admin;

import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.dto.ShopSettingsRequest;
import com.javaboard.shop.service.ShopSettingsAdmin;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@AdminMenu(ShopAdminMenus.SETTINGS)
@RestController
@RequestMapping("/api/admin/shop/settings")
public class ShopSettingsAdminApi {

    private final ShopSettingsAdmin settings;

    public ShopSettingsAdminApi(ShopSettingsAdmin settings) {
        this.settings = settings;
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(@Valid @RequestBody ShopSettingsRequest body) {
        settings.save(body);
    }
}
