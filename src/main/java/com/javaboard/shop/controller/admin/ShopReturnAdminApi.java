package com.javaboard.shop.controller.admin;

import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.dto.ReturnDecision;
import com.javaboard.shop.service.ShopPrivateViewLimit;
import com.javaboard.shop.service.ShopReturnAdmin;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Handling 반품·교환·취소 requests from the order dialog. Every step and every look at a refund account is audited. */
@AdminMenu(ShopAdminMenus.ORDERS)
@RestController
@RequestMapping("/api/admin/shop/returns/{id}")
public class ShopReturnAdminApi {

    private final ShopReturnAdmin returns;
    private final ShopPrivateViewLimit limit;

    public ShopReturnAdminApi(ShopReturnAdmin returns, ShopPrivateViewLimit limit) {
        this.returns = returns;
        this.limit = limit;
    }

    @PostMapping("/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void accept(@PathVariable Long id, @Valid @RequestBody ReturnDecision body) {
        returns.accept(id, body);
    }

    @PostMapping("/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(@PathVariable Long id, @Valid @RequestBody ReturnDecision body) {
        returns.reject(id, body);
    }

    @PostMapping("/arrived")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void arrived(@PathVariable Long id) {
        returns.arrived(id);
    }

    @PostMapping("/refund")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void refund(@PathVariable Long id, @Valid @RequestBody ReturnDecision body) {
        returns.refund(id, body);
    }

    @PostMapping("/exchanged")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void exchanged(@PathVariable Long id) {
        returns.exchanged(id);
    }

    /** The refund account (POST so that a look is never cached or prefetched). */
    @PostMapping("/account")
    public Map<String, String> account(@PathVariable Long id) {
        return Map.of("account", limit.refundAccount(id, () -> returns.account(id)));
    }
}
