package com.javaboard.shop.controller.admin;

import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.dto.AdminOrderView;
import com.javaboard.shop.service.ShopOrderAdmin;
import com.javaboard.shop.service.ShopPrivateViewLimit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The orders screen's API. Opening an order (with its recipient) needs MANAGE, as javaboard's member info, is
 * limited per administrator and audited; so are the next step and cancelling.
 */
@AdminMenu(ShopAdminMenus.ORDERS)
@RestController
@RequestMapping("/api/admin/shop/orders")
public class ShopOrderAdminApi {

    public record StatusRequest(@NotNull(message = "바꿀 상태를 고르세요.") OrderStatus status) {
    }

    private final ShopOrderAdmin orders;
    private final ShopPrivateViewLimit limit;

    public ShopOrderAdminApi(ShopOrderAdmin orders, ShopPrivateViewLimit limit) {
        this.orders = orders;
        this.limit = limit;
    }

    /** POST, not GET: it shows personal data, so it needs the menu's MANAGE permission and a CSRF token. */
    @PostMapping("/{id}/info")
    public AdminOrderView info(@PathVariable Long id) {
        return limit.order(id, () -> orders.view(id));
    }

    @PutMapping("/{id}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void status(@PathVariable Long id, @Valid @RequestBody StatusRequest body) {
        orders.advance(id, body.status());
    }

    /** The 현금영수증 was issued at 홈택스. */
    @PostMapping("/{id}/cash-receipt")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cashReceipt(@PathVariable Long id) {
        orders.cashReceiptIssued(id);
    }

    @PostMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable Long id) {
        orders.cancel(id);
    }
}
