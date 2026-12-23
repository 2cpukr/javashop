package com.javaboard.shop.controller.admin;

import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.dto.FooterRequest;
import com.javaboard.shop.service.ShopFooter;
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
    private final ShopFooter footer;

    public ShopSettingsAdminApi(ShopSettingsAdmin settings, ShopFooter footer) {
        this.settings = settings;
        this.footer = footer;
    }

    /** The shop footer's boxes (the business details). */
    @PutMapping("/footer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveFooter(@Valid @RequestBody FooterRequest body) {
        footer.save(body);
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(@Valid @RequestBody ShopSettingsRequest body) {
        settings.save(body);
    }
}
