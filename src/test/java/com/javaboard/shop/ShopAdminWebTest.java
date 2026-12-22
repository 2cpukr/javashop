package com.javaboard.shop;

import com.javaboard.domain.security.AclPermission;
import com.javaboard.domain.security.AclPolicy;
import com.javaboard.domain.security.AclSubjectType;
import com.javaboard.domain.security.AdminRole;
import com.javaboard.security.menu.AdminMenuAccess;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.domain.ShopCategory;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.dto.OrderRequest;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import com.javaboard.shop.service.ShopCart;
import com.javaboard.shop.service.ShopOrders;
import com.javaboard.shop.service.ShopSettings;
import com.jayway.jsonpath.JsonPath;
import com.javaboard.support.WebIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The shop's admin menus in javaboard's admin screens: products, categories, orders (deposit confirmed, steps,
 * cancelling, the recipient audited) and settings. Usernames start with "shop-admin-".
 */
class ShopAdminWebTest extends WebIntegrationTest {

    private static final String PASSWORD = "Admin!pass12";

    @Autowired private ShopCategoryRepository categories;
    @Autowired private ShopProductRepository products;
    @Autowired private ShopOrderRepository orders;
    @Autowired private ShopCart cart;
    @Autowired private ShopOrders shopOrders;
    @Autowired private ShopSettings settings;

    private ShopCategory servers;
    private Long orderedProduct;

    @BeforeEach
    void catalog() {
        servers = categories.save(new ShopCategory("관리 서버", 1));
    }

    private String superAdmin(String username) {
        members().admin(username, PASSWORD, AdminRole.SUPER_ADMIN);
        return username;
    }

    private int auditCount(String action) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM admin_audit_logs WHERE action = ?", Integer.class, action);
    }

    @Test
    void productsAreAddedChangedAndHiddenFromTheAdminScreen() throws Exception {
        var admin = superAdmin("shop-admin-products");
        var page = page("/admin/shop-products", admin);
        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body()).contains("상품 추가", "쇼핑몰", "/admin/shop-ui/products");

        var created = sendJson("POST", "/api/admin/shop/products", admin, PASSWORD, """
                {"categoryId":%d,"name":"관리 1U 서버","price":900000,"shippingFee":0,"stock":2,
                 "installAvailable":true,"installFee":50000,"visible":true,"description":"설명\\n둘째 줄"}"""
                .formatted(servers.getId()));
        assertThat(created.statusCode()).as(created.body()).isEqualTo(201);
        Integer id = JsonPath.read(created.body(), "$.id");

        var noFee = sendJson("PUT", "/api/admin/shop/products/" + id, admin, PASSWORD, """
                {"name":"관리 1U 서버","price":900000,"installAvailable":true,"visible":true}""");
        assertThat(noFee.statusCode()).isEqualTo(400);
        assertThat(noFee.body()).contains("설치비를 입력해 주세요.");

        var hidden = sendJson("PUT", "/api/admin/shop/products/" + id, admin, PASSWORD, """
                {"categoryId":%d,"name":"관리 1U 서버 (새)","price":950000,"stock":0,"installAvailable":false,
                 "visible":false,"description":"바뀜"}""".formatted(servers.getId()));
        assertThat(hidden.statusCode()).as(hidden.body()).isEqualTo(200);
        var product = products.findById(id.longValue()).orElseThrow();
        assertThat(product.getName()).isEqualTo("관리 1U 서버 (새)");
        assertThat(product.isVisible()).isFalse();
        assertThat(product.isInstallAvailable()).isFalse();
        assertThat(send(htmlRequest("/shop/items/" + id)).statusCode()).isEqualTo(404);

        var list = page("/admin/shop-products?q=" + URLEncoder.encode("관리 1U", StandardCharsets.UTF_8), admin);
        assertThat(list.body()).contains("관리 1U 서버 (새)", "숨김", "품절");
        assertThat(auditCount("SHOP_PRODUCT_CREATE")).isPositive();
        assertThat(auditCount("SHOP_PRODUCT_UPDATE")).isPositive();
    }

    @Test
    void categoriesMoveAndOnlyEmptyOnesAreDeleted() throws Exception {
        var admin = superAdmin("shop-admin-categories");
        var created = sendJson("POST", "/api/admin/shop/categories", admin, PASSWORD, "{\"name\":\"관리 부품\"}");
        assertThat(created.statusCode()).isEqualTo(201);
        Long parts = ((Number) JsonPath.read(created.body(), "$.id")).longValue();
        assertThat(sendJson("PATCH", "/api/admin/shop/categories/" + parts + "/place", admin, PASSWORD,
                "{\"direction\":\"UP\"}").statusCode()).isEqualTo(204);
        var ids = categories.findAllByOrderBySortOrderAscIdAsc().stream().map(ShopCategory::getId).toList();
        assertThat(ids.indexOf(parts)).isEqualTo(ids.indexOf(servers.getId()) - 1);

        products.save(new ShopProduct(servers.getId(), "분류 있는 상품", "", 1000, 0, 1));
        var refused = sendJson("DELETE", "/api/admin/shop/categories/" + servers.getId(), admin, PASSWORD, "");
        assertThat(refused.statusCode()).isEqualTo(409);
        assertThat(sendJson("PUT", "/api/admin/shop/categories/" + parts, admin, PASSWORD, "{\"name\":\"관리 부품들\"}")
                .statusCode()).isEqualTo(204);
        assertThat(sendJson("DELETE", "/api/admin/shop/categories/" + parts, admin, PASSWORD, "").statusCode())
                .isEqualTo(204);
        assertThat(categories.existsById(parts)).isFalse();
        var page = page("/admin/shop-categories", admin);
        assertThat(page.body()).contains("관리 서버", "▲", "이름 바꾸기");
    }

    @Test
    void aDepositIsConfirmedTheOrderMovesOnAndTheRecipientIsAudited() throws Exception {
        var admin = superAdmin("shop-admin-orders");
        var orderId = order("shop-admin-buyer", 2);
        var page = page("/admin/shop-orders?status=AWAITING_DEPOSIT", admin);
        assertThat(page.body()).contains("관리입금자", "입금 확인", "100,000원").doesNotContain("서울시 관리로 1");

        var info = sendJson("POST", "/api/admin/shop/orders/" + orderId + "/info", admin, PASSWORD, "");
        assertThat(info.statusCode()).isEqualTo(200);
        assertThat(info.body()).contains("서울시 관리로 1", "010-1111-2222");
        assertThat(auditCount("SHOP_ORDER_VIEW")).isPositive();

        assertThat(advance(admin, orderId, "PREPARING").statusCode()).isEqualTo(409);
        assertThat(advance(admin, orderId, "PAID").statusCode()).isEqualTo(204);
        assertThat(advance(admin, orderId, "PAID").statusCode()).isEqualTo(409);
        assertThat(advance(admin, orderId, "PREPARING").statusCode()).isEqualTo(204);
        assertThat(orders.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.PREPARING);

        // A paid order can still be canceled by the shop (refunded by hand); the stock comes back.
        var stockBefore = products.findById(orderedProduct).orElseThrow().getStock();
        assertThat(sendJson("POST", "/api/admin/shop/orders/" + orderId + "/cancel", admin, PASSWORD, "").statusCode())
                .isEqualTo(204);
        assertThat(orders.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELED);
        assertThat(products.findById(orderedProduct).orElseThrow().getStock()).isEqualTo(stockBefore + 2);
        assertThat(sendJson("POST", "/api/admin/shop/orders/" + orderId + "/cancel", admin, PASSWORD, "").statusCode())
                .isEqualTo(409);
        assertThat(auditCount("SHOP_ORDER_STATUS")).isGreaterThanOrEqualTo(2);
        assertThat(auditCount("SHOP_ORDER_ADMIN_CANCEL")).isPositive();
    }

    @Test
    void readingTheOrdersIsNotEnoughToSeeTheRecipientAndMembersAreKeptOut() throws Exception {
        var reader = members().admin("shop-admin-reader", PASSWORD, AdminRole.ADMIN);
        aclPolicyRepository.save(AclPolicy.allow(AdminMenuAccess.RESOURCE_TYPE, "shop-orders", AclPermission.READ,
                AclSubjectType.ADMIN, String.valueOf(reader.getId())));
        var orderId = order("shop-admin-buyer2", 1);
        assertThat(page("/admin/shop-orders", "shop-admin-reader").statusCode()).isEqualTo(200);
        assertThat(sendJson("POST", "/api/admin/shop/orders/" + orderId + "/info", "shop-admin-reader", PASSWORD, "")
                .statusCode()).isEqualTo(403);
        assertThat(page("/admin/shop-products", "shop-admin-reader").statusCode()).isEqualTo(403);
        assertThat(sendJson("PUT", "/api/admin/shop/settings", "shop-admin-buyer2", "Member!pass1",
                "{\"name\":\"x\",\"depositDays\":3}").statusCode()).isIn(401, 403);
    }

    @Test
    void theShopSettingsAreSavedApartFromTheSiteSettings() throws Exception {
        var admin = superAdmin("shop-admin-settings");
        var wrong = sendJson("PUT", "/api/admin/shop/settings", admin, PASSWORD,
                "{\"name\":\"관리 쇼핑몰\",\"bankAccount\":\"\",\"depositDays\":40}");
        assertThat(wrong.statusCode()).isEqualTo(400);
        assertThat(wrong.body()).contains("입금 기한은 1일부터 30일까지입니다.");
        var saved = sendJson("PUT", "/api/admin/shop/settings", admin, PASSWORD,
                "{\"name\":\"관리 쇼핑몰\",\"bankAccount\":\"관리은행 111-222\",\"depositDays\":5}");
        assertThat(saved.statusCode()).isEqualTo(204);
        assertThat(settings.get(ShopSettings.NAME, "")).isEqualTo("관리 쇼핑몰");
        assertThat(settings.getInt(ShopSettings.DEPOSIT_DAYS, 0)).isEqualTo(5);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM admin_audit_logs WHERE action = 'SHOP_SETTINGS_UPDATE'"
                + " AND detail LIKE '%관리은행%'", Integer.class)).isZero();
        var page = page("/admin/shop-settings", admin);
        assertThat(page.body()).contains("관리은행 111-222", "입금 기한(일)");
        settings.set(ShopSettings.NAME, ShopSettings.DEFAULT_NAME);
        settings.set(ShopSettings.DEPOSIT_DAYS, String.valueOf(ShopSettings.DEFAULT_DEPOSIT_DAYS));
        settings.set(ShopSettings.BANK_ACCOUNT, "");
    }

    private HttpResponse<String> page(String path, String admin) throws Exception {
        return send(request(path, admin, PASSWORD).setHeader("Accept", "text/html"));
    }

    private HttpResponse<String> advance(String admin, Long orderId, String status) throws Exception {
        return sendJson("PUT", "/api/admin/shop/orders/" + orderId + "/status", admin, PASSWORD,
                "{\"status\":\"" + status + "\"}");
    }

    /** A member's bank-transfer order of {@code quantity} × 50,000원 (no installation). */
    private Long order(String username, int quantity) {
        members().member(username, "Member!pass1", username.replace("shop-admin-", "관리"));
        var userId = members().id(username);
        var product = products.save(new ShopProduct(servers.getId(), "주문 관리 상품", "", 50_000, 0, 10));
        orderedProduct = product.getId();
        cart.add(userId, product.getId(), false, quantity);
        return shopOrders.place(userId, new OrderRequest("받는 관리", "010-1111-2222", "06000", "서울시 관리로 1", null,
                null, null, "관리입금자", false, true)).getId();
    }
}
