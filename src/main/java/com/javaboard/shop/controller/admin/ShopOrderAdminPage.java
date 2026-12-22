package com.javaboard.shop.controller.admin;

import com.javaboard.controller.admin.AdminListPage;
import com.javaboard.controller.admin.AdminPage;
import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.service.ShopOrderAdmin;
import java.util.Arrays;
import org.springframework.http.MediaType;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

/** 주문: orders by status (입금 대기 first to confirm deposits), with the next step and cancelling. */
@AdminMenu(value = ShopAdminMenus.ORDERS, label = "주문", group = ShopAdminMenus.GROUP, order = 1,
        icon = ShopAdminMenus.ORDERS_ICON)
@AdminPage
public class ShopOrderAdminPage {

    private final ShopOrderAdmin orders;

    public ShopOrderAdminPage(ShopOrderAdmin orders) {
        this.orders = orders;
    }

    @GetMapping(value = "/admin/" + ShopAdminMenus.ORDERS, produces = MediaType.TEXT_HTML_VALUE)
    public String orders(@RequestParam(required = false) String status, @RequestParam(required = false) String depositor,
                         @RequestParam(defaultValue = "1") int page, Model model) {
        var selected = Arrays.stream(OrderStatus.values()).filter(value -> value.name().equals(status)).findFirst()
                .orElse(null);
        var name = depositor == null ? "" : depositor.strip();
        AdminListPage.show(model, "orders", page, number -> orders.list(selected, name, number));
        model.addAttribute("statuses", OrderStatus.values());
        model.addAttribute("counts", orders.counts());
        model.addAttribute("status", selected);
        model.addAttribute("depositor", name);
        model.addAttribute("listUrl", UriComponentsBuilder.fromPath("/admin/" + ShopAdminMenus.ORDERS)
                .queryParamIfPresent("status", java.util.Optional.ofNullable(selected).map(Enum::name))
                .queryParamIfPresent("depositor", java.util.Optional.of(name).filter(value -> !value.isEmpty()))
                .build().toUriString());
        return "admin/shop/orders";
    }
}
