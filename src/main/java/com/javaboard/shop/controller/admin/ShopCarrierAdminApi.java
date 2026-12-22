package com.javaboard.shop.controller.admin;

import com.javaboard.dto.common.MoveDirection;
import com.javaboard.dto.common.MoveRequest;
import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.dto.CarrierRequest;
import com.javaboard.shop.service.ShopCarriers;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** The carriers on the shop settings screen (each change audited). */
@AdminMenu(ShopAdminMenus.SETTINGS)
@RestController
@RequestMapping("/api/admin/shop/carriers")
public class ShopCarrierAdminApi {

    private final ShopCarriers carriers;

    public ShopCarrierAdminApi(ShopCarriers carriers) {
        this.carriers = carriers;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Long> create(@Valid @RequestBody CarrierRequest body) {
        return Map.of("id", carriers.create(body));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable Long id, @Valid @RequestBody CarrierRequest body) {
        carriers.update(id, body);
    }

    /** One place up or down (javaboard's ▲▼ buttons); nothing at either end. */
    @PatchMapping("/{id}/place")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void place(@PathVariable Long id, @Valid @RequestBody MoveRequest body) {
        carriers.move(id, body.direction() == MoveDirection.UP);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        carriers.delete(id);
    }
}
