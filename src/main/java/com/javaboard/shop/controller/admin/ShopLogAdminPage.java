package com.javaboard.shop.controller.admin;

import com.javaboard.controller.admin.AdminListPage;
import com.javaboard.controller.admin.AdminPage;
import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.admin.ShopLogKind;
import com.javaboard.shop.dto.ShopLogFilter;
import com.javaboard.shop.dto.ShopLogView;
import com.javaboard.shop.service.ShopLogRetention;
import com.javaboard.shop.service.ShopLogs;
import com.javaboard.shop.service.ShopPrivateViewLimit;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Map;

/** 쇼핑몰 로그: what administrators, members and the server did in the shop, apart from javaboard's audit logs. */
@AdminMenu(value = ShopAdminMenus.LOGS, label = "쇼핑몰 로그", group = ShopAdminMenus.GROUP, order = 7,
        icon = ShopAdminMenus.LOGS_ICON)
@AdminPage
public class ShopLogAdminPage {

    private static final String PATH = "/admin/" + ShopAdminMenus.LOGS;

    private final ShopLogs logs;
    private final ShopLogRetention retention;
    private final ShopPrivateViewLimit limit;

    public ShopLogAdminPage(ShopLogs logs, ShopLogRetention retention, ShopPrivateViewLimit limit) {
        this.logs = logs;
        this.retention = retention;
        this.limit = limit;
    }

    @GetMapping(value = PATH, produces = MediaType.TEXT_HTML_VALUE)
    public String page(@RequestParam(required = false) String kind, @RequestParam(required = false) String action,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(required = false) String q, @RequestParam(defaultValue = "1") int page, Model model) {
        var filter = ShopLogFilter.of(kind, action, from, to, q);
        AdminListPage.show(model, "logs", page, number -> logs.page(filter, number));
        model.addAttribute("filter", filter);
        model.addAttribute("kinds", ShopLogKind.values());
        var everything = logs.seesEverything();
        model.addAttribute("everything", everything);
        model.addAttribute("actions", Arrays.stream(ShopAuditAction.values()).filter(one -> everything || !one.system())
                .filter(one -> filter.kind() == null || one.kind() == filter.kind()).toList());
        model.addAttribute("years", retention.years());
        model.addAttribute("listUrl", filter.link(PATH));
        return "admin/shop/logs";
    }

    /** The stack trace of a server error, read when it is opened. */
    @GetMapping(value = "/api/admin/shop/logs/{id}/trace", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public Map<String, String> trace(@PathVariable Long id) {
        return Map.of("trace", logs.trace(id));
    }

    /** The username and IP address of a member's row, for a super administrator (limited, and logged itself). */
    @PostMapping(value = "/api/admin/shop/logs/{id}/member", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ShopLogView.Member member(@PathVariable Long id) {
        return limit.logMember(id, () -> logs.member(id));
    }
}
