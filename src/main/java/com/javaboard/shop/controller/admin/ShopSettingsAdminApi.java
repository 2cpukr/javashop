package com.javaboard.shop.controller.admin;

import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.dto.FooterRequest;
import com.javaboard.shop.service.ShopFooter;
import com.javaboard.shop.service.ShopReturnPolicy;
import com.javaboard.shop.dto.ReturnPolicyRequest;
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
    private final ShopReturnPolicy returns;

    public ShopSettingsAdminApi(ShopSettingsAdmin settings, ShopFooter footer, ShopReturnPolicy returns) {
        this.returns = returns;
        this.settings = settings;
        this.footer = footer;
    }

    /** The shop footer's boxes (the business details). */
    @PutMapping("/footer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveFooter(@Valid @RequestBody FooterRequest body) {
        footer.save(body);
    }

    /** The 반품·교환·환불 rules. */
    @PutMapping("/returns")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveReturns(@Valid @RequestBody ReturnPolicyRequest body) {
        returns.save(body);
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(@Valid @RequestBody ShopSettingsRequest body) {
        settings.save(body);
    }
}
