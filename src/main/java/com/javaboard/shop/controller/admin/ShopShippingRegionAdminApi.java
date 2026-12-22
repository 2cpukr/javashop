package com.javaboard.shop.controller.admin;

import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.dto.ShippingRegionRequest;
import com.javaboard.shop.service.ShopShippingRegions;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** The extra shipping regions on the shop settings screen (each change audited). */
@AdminMenu(ShopAdminMenus.SETTINGS)
@RestController
@RequestMapping("/api/admin/shop/shipping-regions")
public class ShopShippingRegionAdminApi {

    private final ShopShippingRegions regions;

    public ShopShippingRegionAdminApi(ShopShippingRegions regions) {
        this.regions = regions;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Long> create(@Valid @RequestBody ShippingRegionRequest body) {
        return Map.of("id", regions.create(body));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable Long id, @Valid @RequestBody ShippingRegionRequest body) {
        regions.update(id, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        regions.delete(id);
    }
}
