package com.javaboard.shop;

import com.javaboard.domain.security.AdminRole;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.domain.ShopCarrier;
import com.javaboard.shop.domain.ShopCategory;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.repository.ShopCarrierRepository;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Sending an order (배송 추적): parcels by carrier and invoice, the installation visit, the orders list's filters and
 * 일부 발송, the history, and what the member sees on the web and in the app. Usernames start with "shop-ship-".
 */
class ShopShipmentWebTest extends ShopWebTest {

    private static final String ADMIN_PASSWORD = "Admin!pass12";

    @Autowired private ShopCategoryRepository categories;
    @Autowired private ShopProductRepository products;
    @Autowired private ShopOrderRepository orders;
    @Autowired private ShopOrderItemRepository orderItems;
    @Autowired private ShopCarrierRepository carriers;

    private ShopProduct server;
    private ShopProduct ssd;
    private ShopProduct hdd;

    @BeforeEach
    void catalog() {
        var category = categories.save(new ShopCategory("발송 분류", 1));
        server = new ShopProduct(category.getId(), "발송 1U 서버", "설명", 1_000_000, 0, 10);
        server.offerInstallation(100_000L);
        server = products.save(server);
        ssd = products.save(new ShopProduct(category.getId(), "발송 SSD", "설명", 90_000, 3_000, 10));
        hdd = products.save(new ShopProduct(category.getId(), "발송 HDD", "설명", 240_000, 3_000, 10));
    }

    @Test
    void anOrderIsSentInPartsVisitedAndTheMemberFollowsIt() throws Exception {
        var admin = admin("shop-ship-admin1");
        var user = "shop-ship-buyer";
        var orderId = order(user);
        var cj = cj();

        // Not before the deposit is confirmed.
        assertThat(ship(admin, orderId, cj.getId(), "6012-3456-7890", item(orderId, ssd)).statusCode()).isEqualTo(409);
        assertThat(advance(admin, orderId, "PAID").statusCode()).isEqualTo(204);
        // An installed product goes with the visit, not a parcel.
        assertThat(ship(admin, orderId, cj.getId(), "6012-3456-7890", item(orderId, server)).statusCode()).isEqualTo(409);
        assertThat(ship(admin, orderId, cj.getId(), "6012 3456", item(orderId, ssd)).statusCode()).isEqualTo(400);
        assertThat(ship(admin, orderId, cj.getId(), "6012-3456-7890", item(orderId, ssd)).statusCode()).isEqualTo(201);
        assertThat(ship(admin, orderId, cj.getId(), "6012-0000-0000", item(orderId, ssd)).statusCode()).isEqualTo(409);
        assertThat(orders.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.SHIPPING);

        var tomorrow = LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(3);
        assertThat(sendJson("PUT", "/api/admin/shop/orders/" + orderId + "/visit", admin, ADMIN_PASSWORD,
                "{\"day\":\"" + tomorrow + "\",\"time\":\"오전\",\"technician\":\"김설치\"}").statusCode()).isEqualTo(204);

        var partial = page("/shop-admin/shop-orders?status=PARTIAL", admin, ADMIN_PASSWORD).body();
        assertThat(partial).contains("일부 발송", "CJ대한통운 6012-3456-7890", "1개 남음", "설치 ");
        assertThat(page("/shop-admin/shop-orders?field=invoice&q=3456", admin, ADMIN_PASSWORD).body()).contains("발송 1U 서버 외 2건");
        assertThat(page("/shop-admin/shop-orders?field=invoice&q=9999", admin, ADMIN_PASSWORD).body()).contains("주문이 없습니다.");
        assertThat(page("/shop-admin/shop-orders?field=recipient&q=" + encode("받는 분") + "&carrier=" + encode("CJ대한통운"),
                admin, ADMIN_PASSWORD).body()).contains("발송 1U 서버 외 2건");
        assertThat(page("/shop-admin/shop-orders?carrier=" + encode("한진택배"), admin, ADMIN_PASSWORD).body())
                .contains("주문이 없습니다.");
        assertThat(page("/shop-admin/shop-orders?field=product&q=HDD", admin, ADMIN_PASSWORD).body()).contains("발송 1U 서버 외 2건");
        assertThat(page("/shop-admin/shop-orders?from=" + tomorrow.plusDays(30), admin, ADMIN_PASSWORD).body())
                .contains("주문이 없습니다.");

        var info = sendJson("POST", "/api/admin/shop/orders/" + orderId + "/info", admin, ADMIN_PASSWORD, "").body();
        assertThat(info).contains("\"unsent\":[\"발송 HDD × 1\"]", "shop-ship-admin1",
                "발송: CJ대한통운 6012-3456-7890 · 발송 SSD", "설치 일정:", "기사 김설치", "\"by\":\"저절로\"");
        long shipmentId = JsonPath.<Integer>read(info, "$.delivery.parcels[0].id");

        var member = page("/shop/orders/" + orderId, user, MEMBER_PASSWORD).body();
        assertThat(member).contains("진행", "배송·설치", "배송 조회", "https://trace.cjlogistics.com/next/tracking.html?wblNo=6012-3456-7890",
                "설치 기사 방문", "보낼 준비 중", "발송 HDD × 1", "주문했어요", "입금이 확인됐어요", "발송 SSD를 보냈어요 (CJ대한통운)",
                "오전으로 정해졌어요").doesNotContain("shop-ship-admin1");
        var token = appToken(user, MEMBER_PASSWORD);
        var app = appCall("GET", "/api/v1/shop/orders/" + orderId + "/tracking", token, null);
        assertThat(app.body()).contains("\"steps\"", "\"trackingLink\":\"https://trace.cjlogistics.com", "입금이 확인됐어요")
                .doesNotContain("shop-ship-admin1");

        // The rest goes out; then delivered and installed.
        assertThat(ship(admin, orderId, cj.getId(), "7000-1111-2222", item(orderId, hdd)).statusCode()).isEqualTo(201);
        assertThat(page("/shop-admin/shop-orders?status=PARTIAL", admin, ADMIN_PASSWORD).body()).contains("주문이 없습니다.");
        assertThat(sendJson("POST", "/api/admin/shop/orders/" + orderId + "/shipments/" + shipmentId + "/delivered",
                admin, ADMIN_PASSWORD, "").statusCode()).isEqualTo(204);
        assertThat(sendJson("POST", "/api/admin/shop/orders/" + orderId + "/shipments/" + shipmentId + "/delivered",
                admin, ADMIN_PASSWORD, "").statusCode()).isEqualTo(409);
        assertThat(sendJson("POST", "/api/admin/shop/orders/" + orderId + "/installed", admin, ADMIN_PASSWORD, "")
                .statusCode()).isEqualTo(204);
        assertThat(page("/shop/orders/" + orderId, user, MEMBER_PASSWORD).body()).contains("배송 완료", "설치가 끝났어요");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM admin_audit_logs WHERE action LIKE 'SHOP_SHIPMENT_%'",
                Integer.class)).isGreaterThanOrEqualTo(3);
        members().member("shop-ship-other", MEMBER_PASSWORD, "발송남");
        assertThat(appCall("GET", "/api/v1/shop/orders/" + orderId + "/tracking", appToken("shop-ship-other", MEMBER_PASSWORD),
                null).statusCode()).isEqualTo(404);
    }

    @Test
    void carriersAreAddedMovedAndDeletedWithoutChangingSentParcels() throws Exception {
        var admin = admin("shop-ship-admin2");
        cj();
        assertThat(sendJson("POST", "/api/admin/shop/carriers", admin, ADMIN_PASSWORD,
                "{\"name\":\"경동택배\",\"trackingUrl\":\"http://kdexp.com/?no={송장}\"}").statusCode()).isEqualTo(400);
        assertThat(sendJson("POST", "/api/admin/shop/carriers", admin, ADMIN_PASSWORD,
                "{\"name\":\"경동택배\",\"trackingUrl\":\"https://kdexp.com/track\"}").statusCode()).isEqualTo(400);
        var created = sendJson("POST", "/api/admin/shop/carriers", admin, ADMIN_PASSWORD,
                "{\"name\":\"시험 화물\",\"trackingUrl\":\"\"}");
        assertThat(created.statusCode()).isEqualTo(201);
        long carrierId = JsonPath.<Integer>read(created.body(), "$.id");
        assertThat(sendJson("PATCH", "/api/admin/shop/carriers/" + carrierId + "/place", admin, ADMIN_PASSWORD,
                "{\"direction\":\"UP\"}").statusCode()).isEqualTo(204);
        var all = carriers.findAllByOrderBySortOrderAscIdAsc();
        assertThat(all.get(all.size() - 2).getId()).isEqualTo(carrierId);
        assertThat(page("/shop-admin/shop-settings", admin, ADMIN_PASSWORD).body()).contains("택배사", "시험 화물", "(링크 없음)");

        var orderId = order("shop-ship-buyer2");
        advance(admin, orderId, "PAID");
        assertThat(ship(admin, orderId, carrierId, "A-1", item(orderId, ssd)).statusCode()).isEqualTo(201);
        assertThat(sendJson("DELETE", "/api/admin/shop/carriers/" + carrierId, admin, ADMIN_PASSWORD, "").statusCode())
                .isEqualTo(204);
        assertThat(page("/shop/orders/" + orderId, "shop-ship-buyer2", MEMBER_PASSWORD).body())
                .contains("시험 화물 A-1").doesNotContain("배송 조회 ↗");
        assertThat(sendJson("PUT", "/api/admin/shop/orders/" + orderId + "/visit", admin, ADMIN_PASSWORD,
                "{\"day\":null}").statusCode()).isEqualTo(400);
    }

    /** The tests' tables come from the entities, so the carriers V2005 adds are added here. */
    private ShopCarrier cj() {
        return carriers.findAllByOrderBySortOrderAscIdAsc().stream().filter(one -> one.getName().equals("CJ대한통운"))
                .findFirst().orElseGet(() -> carriers.save(new ShopCarrier("CJ대한통운",
                        "https://trace.cjlogistics.com/next/tracking.html?wblNo={송장}", 1)));
    }

    private static String encode(String value) {
        return java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8);
    }

    private String admin(String username) {
        members().admin(username, ADMIN_PASSWORD, AdminRole.SUPER_ADMIN);
        return username;
    }

    /** A member's order of the server with installation, an SSD and an HDD. */
    private Long order(String user) throws Exception {
        members().member(user, MEMBER_PASSWORD, user.replace("shop-ship-", "발송"));
        post(user, "/shop/cart", Map.of("productId", server.getId().toString(), "install", "true", "quantity", "1"));
        post(user, "/shop/cart", Map.of("productId", ssd.getId().toString(), "quantity", "1"));
        post(user, "/shop/cart", Map.of("productId", hdd.getId().toString(), "quantity", "1"));
        assertThat(post(user, "/shop/orders", orderFields(true)).statusCode()).isEqualTo(302);
        return orders.findByUserIdOrderByIdDesc(members().id(user)).getFirst().getId();
    }

    private Long item(Long orderId, ShopProduct product) {
        return orderItems.findByOrderIdOrderById(orderId).stream()
                .filter(item -> product.getId().equals(item.getProductId())).findFirst().orElseThrow().getId();
    }

    private HttpResponse<String> ship(String admin, Long orderId, Long carrierId, String invoice, Long itemId) throws Exception {
        return sendJson("POST", "/api/admin/shop/orders/" + orderId + "/shipments", admin, ADMIN_PASSWORD,
                "{\"carrierId\":" + carrierId + ",\"invoice\":\"" + invoice + "\",\"itemIds\":[" + itemId + "]}");
    }

    private HttpResponse<String> advance(String admin, Long orderId, String status) throws Exception {
        return sendJson("PUT", "/api/admin/shop/orders/" + orderId + "/status", admin, ADMIN_PASSWORD,
                "{\"status\":\"" + status + "\"}");
    }
}
