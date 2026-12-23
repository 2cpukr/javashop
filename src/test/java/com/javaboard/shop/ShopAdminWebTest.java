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

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URLEncoder;
import javax.imageio.ImageIO;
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
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM shop_audit_logs WHERE action = ?", Integer.class, action);
    }

    @Test
    void productsAreAddedWithPhotosAndAnEditorDescriptionThenHidden() throws Exception {
        var admin = superAdmin("shop-admin-products");
        assertThat(page("/shop-admin/shop-products", admin).body()).contains("상품 추가", "쇼핑몰", "/shop-admin/shop-products/new");
        assertThat(page("/shop-admin/shop-products/new", admin).body()).contains("data-rich-editor", "사진 올리기", "/site-ui/editor");

        var photo = upload(admin, png(40, 30));
        var second = upload(admin, png(20, 20));
        var inBody = upload(admin, png(30, 10));
        assertThat(uploadFile("/shop-admin/shop-images", admin, PASSWORD, "bad.png", "image/png", new byte[]{1, 2, 3})
                .statusCode()).isEqualTo(400);
        var doc = """
                {"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"굵은 설명","marks":[{"type":"bold"}]}]},
                 {"type":"image","attrs":{"id":%d}},{"type":"script","content":[{"type":"text","text":"zqshopscript"}]}]}"""
                .formatted(inBody).replace("\n", " ");
        var created = sendJson("POST", "/api/admin/shop/products", admin, PASSWORD, """
                {"categoryId":%d,"name":"관리 1U 서버","price":900000,"shippingFee":0,"stock":2,
                 "installAvailable":true,"installFee":50000,"visible":true,"content":"굵은 설명",
                 "contentDoc":%s,"photoIds":[%d,%d]}""".formatted(servers.getId(), jsonString(doc), second, photo));
        assertThat(created.statusCode()).as(created.body()).isEqualTo(201);
        Long id = ((Number) JsonPath.read(created.body(), "$.id")).longValue();

        var stored = products.findById(id).orElseThrow();
        var secondName = storedName(second);
        assertThat(stored.getCoverImage()).as("the first photo is the cover").isEqualTo(secondName);
        assertThat(stored.getDescription()).contains("굵은 설명").doesNotContain("<");
        var item = send(htmlRequest("/shop/items/" + id)).body();
        assertThat(item).contains("<strong>굵은 설명</strong>", "/shop-images/m/" + storedName(inBody),
                "/shop-images/m/" + secondName, "/shop-images/s/" + storedName(photo)).doesNotContain("<script>zqshopscript", "/admin/shop-images", "/shop-admin/");
        assertThat(send(htmlRequest("/shop")).body()).contains("/shop-images/s/" + secondName);
        assertThat(send(request("/shop-images/" + secondName)).statusCode()).as("photos are public").isEqualTo(200);
        assertThat(send(request("/shop/api/v1/products/" + id)).body()).contains("\"photos\":[\"/shop-images/m/" + secondName);

        var noFee = sendJson("PUT", "/api/admin/shop/products/" + id, admin, PASSWORD, """
                {"name":"관리 1U 서버","price":900000,"installAvailable":true,"visible":true}""");
        assertThat(noFee.statusCode()).isEqualTo(400);
        assertThat(noFee.body()).contains("설치비를 입력해 주세요.");

        // Dropping a photo and the description image deletes them; the other product's image cannot be taken.
        var other = products.save(new ShopProduct(servers.getId(), "남의 상품", "", 1000, 0, 1));
        var othersImage = upload(admin, png(5, 5));
        jdbcTemplate.update("UPDATE shop_images SET product_id = ? WHERE id = ?", other.getId(), othersImage);
        assertThat(sendJson("PUT", "/api/admin/shop/products/" + id, admin, PASSWORD, """
                {"name":"관리 1U 서버","price":900000,"installAvailable":false,"visible":true,"photoIds":[%d]}"""
                .formatted(othersImage)).statusCode()).isEqualTo(400);
        var hidden = sendJson("PUT", "/api/admin/shop/products/" + id, admin, PASSWORD, """
                {"categoryId":%d,"name":"관리 1U 서버 (새)","price":950000,"stock":0,"installAvailable":false,
                 "visible":false,"content":"바뀜","photoIds":[%d]}""".formatted(servers.getId(), photo));
        assertThat(hidden.statusCode()).as(hidden.body()).isEqualTo(200);
        var product = products.findById(id).orElseThrow();
        assertThat(product.getName()).isEqualTo("관리 1U 서버 (새)");
        assertThat(product.isVisible()).isFalse();
        assertThat(product.getDescriptionDoc()).isNull();
        assertThat(product.getCoverImage()).isEqualTo(storedName(photo));
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM shop_images WHERE id IN (?, ?)", Integer.class,
                second, inBody)).isZero();
        assertThat(send(htmlRequest("/shop/items/" + id)).statusCode()).isEqualTo(404);

        var list = page("/shop-admin/shop-products?q=" + URLEncoder.encode("관리 1U", StandardCharsets.UTF_8), admin);
        assertThat(list.body()).contains("관리 1U 서버 (새)", "숨김", "품절");
        assertThat(page("/shop-admin/shop-products/" + id, admin).body()).contains("관리 1U 서버 (새)", "/shop-admin/shop-images/" + photo);
        assertThat(auditCount("SHOP_PRODUCT_CREATE")).isPositive();
        assertThat(auditCount("SHOP_PRODUCT_UPDATE")).isPositive();
    }

    private long upload(String admin, byte[] png) throws Exception {
        var answer = uploadFile("/shop-admin/shop-images", admin, PASSWORD, "photo.png", "image/png", png);
        assertThat(answer.statusCode()).as(answer.body()).isEqualTo(200);
        return ((Number) JsonPath.read(answer.body(), "$.id")).longValue();
    }

    private String storedName(long imageId) {
        return jdbcTemplate.queryForObject("SELECT stored_name FROM shop_images WHERE id = ?", String.class, imageId);
    }

    private static byte[] png(int width, int height) throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }

    private static String jsonString(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ") + "\"";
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
        var page = page("/shop-admin/shop-categories", admin);
        assertThat(page.body()).contains("관리 서버", "▲", "이름 바꾸기");
    }

    @Test
    void aDepositIsConfirmedTheOrderMovesOnAndTheRecipientIsAudited() throws Exception {
        var admin = superAdmin("shop-admin-orders");
        var orderId = order("shop-admin-buyer", 2);
        var page = page("/shop-admin/shop-orders?status=AWAITING_DEPOSIT", admin);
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
    void theShopMenusOpenAtTheShopDoorOnly() throws Exception {
        var admin = superAdmin("shop-admin-door");
        var moved = page("/admin/shop-orders", admin);
        assertThat(moved.statusCode()).isEqualTo(302);
        assertThat(location(moved)).endsWith("/shop-admin/shop-orders");
        assertThat(page("/shop-admin/shop-orders", admin).body()).contains("쇼핑몰 관리", "href=\"/shop-admin/shop-products\"",
                "href=\"/admin/dashboard\"").doesNotContain("href=\"/admin/settings\"");
        assertThat(page("/admin/dashboard", admin).body()).contains("href=\"/shop-admin/\"")
                .doesNotContain("shop-orders");
        assertThat(page("/shop-admin/settings", admin).statusCode()).isEqualTo(404);
    }

    @Test
    void readingTheOrdersIsNotEnoughToSeeTheRecipientAndMembersAreKeptOut() throws Exception {
        var reader = members().admin("shop-admin-reader", PASSWORD, AdminRole.ADMIN);
        aclPolicyRepository.save(AclPolicy.allow(AdminMenuAccess.RESOURCE_TYPE, "shop-orders", AclPermission.READ,
                AclSubjectType.ADMIN, String.valueOf(reader.getId())));
        var orderId = order("shop-admin-buyer2", 1);
        assertThat(page("/shop-admin/shop-orders", "shop-admin-reader").statusCode()).isEqualTo(200);
        assertThat(sendJson("POST", "/api/admin/shop/orders/" + orderId + "/info", "shop-admin-reader", PASSWORD, "")
                .statusCode()).isEqualTo(403);
        assertThat(page("/shop-admin/shop-products", "shop-admin-reader").statusCode()).isEqualTo(403);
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
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM shop_audit_logs WHERE action = 'SHOP_SETTINGS_UPDATE'"
                + " AND detail LIKE '%관리은행%'", Integer.class)).isZero();
        var page = page("/shop-admin/shop-settings", admin);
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
        cart.add(userId, product.getId(), null, false, quantity);
        return shopOrders.place(userId, new OrderRequest("받는 관리", "010-1111-2222", "06000", "서울시 관리로 1", null,
                null, null, "관리입금자", false, true, null, null, null, null, null)).getId();
    }
}
