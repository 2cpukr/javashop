package com.javaboard.shop.controller;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.domain.Recipient;
import com.javaboard.shop.dto.CartLine;
import com.javaboard.shop.dto.CartTotals;
import com.javaboard.shop.dto.OrderRequest;
import com.javaboard.shop.service.ShopCart;
import com.javaboard.shop.service.ShopOrders;
import com.javaboard.shop.service.ShopSettings;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

/** The order form, placing an order (bank transfer), "내 주문" and canceling an unpaid order. Members only. */
@Controller
public class ShopOrderController {

    private final ShopCart cart;
    private final ShopOrders orders;
    private final ShopSettings settings;

    public ShopOrderController(ShopCart cart, ShopOrders orders, ShopSettings settings) {
        this.cart = cart;
        this.orders = orders;
        this.settings = settings;
    }

    @GetMapping("/shop/order")
    public String form(Authentication authentication, Model model) {
        var userId = ShopMember.id(authentication);
        var saved = orders.savedAddress(userId).orElse(new Recipient("", "", "", "", ""));
        var request = new OrderRequest(saved.name(), saved.phone(), saved.postcode(), saved.address1(), saved.address2(),
                null, null, saved.name(), true, false);
        return showForm(userId, request, null, model);
    }

    @PostMapping("/shop/orders")
    public String place(@RequestParam(required = false) String name, @RequestParam(required = false) String phone,
                        @RequestParam(required = false) String postcode, @RequestParam(required = false) String address1,
                        @RequestParam(required = false) String address2,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate installDate,
                        @RequestParam(required = false) String installRequest,
                        @RequestParam(required = false) String depositorName,
                        @RequestParam(defaultValue = "false") boolean keepAddress,
                        @RequestParam(defaultValue = "false") boolean agree,
                        Authentication authentication, Model model) {
        var userId = ShopMember.id(authentication);
        var request = new OrderRequest(name, phone, postcode, address1, address2, installDate, installRequest,
                depositorName, keepAddress, agree);
        try {
            var order = orders.place(userId, request);
            return "redirect:/shop/orders/" + order.getId() + "?placed";
        } catch (BusinessException refused) {
            return showForm(userId, request, refused.getMessage(), model);
        }
    }

    @GetMapping("/shop/orders")
    public String mine(Authentication authentication, Model model) {
        model.addAttribute("orders", orders.mine(ShopMember.id(authentication)));
        return "shop/orders";
    }

    @GetMapping("/shop/orders/{id}")
    public String one(@PathVariable Long id, @RequestParam(required = false) String placed,
                      Authentication authentication, Model model) {
        var view = orders.mine(ShopMember.id(authentication), id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("view", view);
        model.addAttribute("placed", placed != null);
        model.addAttribute("bankAccount", settings.get(ShopSettings.BANK_ACCOUNT, ""));
        return "shop/order-detail";
    }

    @PostMapping("/shop/orders/{id}/cancel")
    public String cancel(@PathVariable Long id, Authentication authentication) {
        orders.cancel(ShopMember.id(authentication), id);
        return "redirect:/shop/orders/" + id;
    }

    private String showForm(Long userId, OrderRequest request, String error, Model model) {
        var lines = cart.lines(userId);
        if (lines.isEmpty()) {
            return "redirect:/shop/cart";
        }
        model.addAttribute("lines", lines);
        model.addAttribute("totals", CartTotals.of(lines));
        model.addAttribute("installation", lines.stream().anyMatch(CartLine::install));
        model.addAttribute("consentNeeded", orders.consentNeeded(userId));
        model.addAttribute("earliestInstall", orders.today().plusDays(1));
        model.addAttribute("form", request);
        model.addAttribute("error", error);
        return "shop/order";
    }
}
