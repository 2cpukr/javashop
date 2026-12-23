package com.javaboard.shop.controller;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.domain.ReturnKind;
import com.javaboard.shop.domain.ReturnReason;
import com.javaboard.shop.dto.ReturnOptions;
import com.javaboard.shop.dto.ReturnRequest;
import com.javaboard.shop.service.ShopReturnPolicy;
import com.javaboard.shop.service.ShopReturns;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * The member's 반품·교환·취소 request form for an order, and the shop's 반품·교환·환불 guide ({@link #POLICY}, for
 * everyone).
 */
@Controller
public class ShopReturnController {

    public static final String POLICY = "/shop/returns-policy";

    private final ShopReturns returns;
    private final ShopReturnPolicy policy;

    public ShopReturnController(ShopReturns returns, ShopReturnPolicy policy) {
        this.returns = returns;
        this.policy = policy;
    }

    @GetMapping(POLICY)
    public String policy(Model model) {
        model.addAttribute("policy", policy.current());
        return "shop/returns-policy";
    }

    @GetMapping("/shop/orders/{id}/returns/new")
    public String form(@PathVariable Long id, @RequestParam(defaultValue = "RETURN") String kind,
                       Authentication authentication, Model model) {
        var options = returns.options(ShopMember.id(authentication), id);
        var chosen = kindOf(kind);
        if (chosen == ReturnKind.CANCEL ? !options.cancelable() : !options.returnable()) {
            return "redirect:/shop/orders/" + id;
        }
        return show(id, chosen, options, new ReturnRequest(chosen.name(), List.of(), null, null, null, null, null),
                null, model);
    }

    @PostMapping("/shop/orders/{id}/returns")
    public String request(@PathVariable Long id, @RequestParam(required = false) String kind,
                          @RequestParam(required = false) List<Long> items, @RequestParam(required = false) String reason,
                          @RequestParam(required = false) String detail, @RequestParam(required = false) String bank,
                          @RequestParam(required = false) String accountNumber,
                          @RequestParam(required = false) String holder, Authentication authentication, Model model) {
        var userId = ShopMember.id(authentication);
        var request = new ReturnRequest(kind, items, reason, detail, bank, accountNumber, holder);
        try {
            returns.request(userId, id, request);
            return "redirect:/shop/orders/" + id;
        } catch (BusinessException refused) {
            if (refused.getStatus() == HttpStatus.NOT_FOUND) {
                throw refused;
            }
            return show(id, kindOf(kind), returns.options(userId, id), request, refused.getMessage(), model);
        }
    }

    private String show(Long id, ReturnKind kind, ReturnOptions options, ReturnRequest form, String error, Model model) {
        model.addAttribute("orderId", id);
        model.addAttribute("kind", kind);
        model.addAttribute("options", options);
        model.addAttribute("form", form);
        model.addAttribute("reasons", ReturnReason.values());
        model.addAttribute("error", error);
        return "shop/return-form";
    }

    private static ReturnKind kindOf(String kind) {
        try {
            return ReturnKind.valueOf(kind == null ? "" : kind);
        } catch (IllegalArgumentException wrong) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
