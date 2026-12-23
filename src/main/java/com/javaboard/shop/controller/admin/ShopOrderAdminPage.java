package com.javaboard.shop.controller.admin;

import com.javaboard.controller.admin.AdminListPage;
import com.javaboard.controller.admin.AdminPage;
import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.service.settings.ServiceTimeZone;
import com.javaboard.shop.dto.OrderFilter;
import com.javaboard.shop.service.ShopCarriers;
import com.javaboard.shop.service.ShopOrderAdmin;
import com.javaboard.shop.service.ShopReturnAdmin;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Arrays;
import org.springframework.http.MediaType;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

/** 주문: orders by status, 일부 발송, order days and a search, with the next step, cancelling and sending (in the dialog). */
@AdminMenu(value = ShopAdminMenus.ORDERS, label = "주문", group = ShopAdminMenus.GROUP, order = 1,
        icon = ShopAdminMenus.ORDERS_ICON)
@AdminPage
public class ShopOrderAdminPage {

    /** The 일부 발송 tab's status value. */
    static final String PARTIAL = "PARTIAL";
    static final String RECEIPT = "RECEIPT";
    /** The 반품·교환·취소 요청 tab's status value. */
    static final String RETURNS = "RETURNS";

    /** What the search box looks in. */
    static final Map<String, String> FIELDS = new LinkedHashMap<>();

    static {
        FIELDS.put("invoice", "송장 번호");
        FIELDS.put("recipient", "받는 분");
        FIELDS.put("product", "상품");
        FIELDS.put("depositor", "입금자명");
    }

    private final ShopOrderAdmin orders;
    private final ShopCarriers carriers;
    private final ServiceTimeZone timeZone;
    private final ShopReturnAdmin returnAdmin;

    public ShopOrderAdminPage(ShopOrderAdmin orders, ShopCarriers carriers, ServiceTimeZone timeZone,
                              ShopReturnAdmin returnAdmin) {
        this.returnAdmin = returnAdmin;
        this.orders = orders;
        this.carriers = carriers;
        this.timeZone = timeZone;
    }

    @GetMapping(value = "/admin/" + ShopAdminMenus.ORDERS, produces = MediaType.TEXT_HTML_VALUE)
    public String orders(@RequestParam(required = false) String status, @RequestParam(required = false) LocalDate from,
                         @RequestParam(required = false) LocalDate to, @RequestParam(required = false) String field,
                         @RequestParam(required = false) String q, @RequestParam(required = false) String carrier,
                         @RequestParam(defaultValue = "1") int page, Model model) {
        var partial = PARTIAL.equals(status);
        var receipt = RECEIPT.equals(status);
        var returns = RETURNS.equals(status);
        var selected = Arrays.stream(OrderStatus.values()).filter(value -> value.name().equals(status)).findFirst()
                .orElse(null);
        var filter = new OrderFilter(selected, partial, receipt, returns, from, to, FIELDS.containsKey(field) ? field : null, q, carrier);
        AdminListPage.show(model, "orders", page, number -> orders.list(filter, timeZone.zone(), number));
        model.addAttribute("statuses", OrderStatus.values());
        model.addAttribute("counts", orders.counts());
        model.addAttribute("partialCount", orders.partialCount());
        model.addAttribute("status", selected);
        model.addAttribute("partial", partial);
        model.addAttribute("receiptTab", receipt);
        model.addAttribute("receiptCount", orders.receiptPendingCount());
        model.addAttribute("returnsTab", returns);
        model.addAttribute("returnsCount", returnAdmin.openOrderCount());
        model.addAttribute("filter", filter);
        model.addAttribute("fields", FIELDS);
        model.addAttribute("carriers", carriers.list());
        model.addAttribute("listUrl", UriComponentsBuilder.fromPath("/admin/" + ShopAdminMenus.ORDERS)
                .queryParamIfPresent("status", Optional.ofNullable(partial ? PARTIAL : receipt ? RECEIPT : returns ? RETURNS
                        : selected == null ? null : selected.name()))
                .queryParamIfPresent("from", Optional.ofNullable(from))
                .queryParamIfPresent("to", Optional.ofNullable(to))
                .queryParamIfPresent("field", Optional.ofNullable(filter.q()).map(text -> filter.field()))
                .queryParamIfPresent("q", Optional.ofNullable(filter.q()))
                .queryParamIfPresent("carrier", Optional.ofNullable(filter.carrier()))
                .encode().build().toUriString());
        return "admin/shop/orders";
    }
}
