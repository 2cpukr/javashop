package com.javaboard.shop;

import com.javaboard.service.request.RequestKeys;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.domain.ShopCategory;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.repository.ShopCartItemRepository;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopConsentRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import com.javaboard.shop.service.ShopMemberDataCleaner;
import com.javaboard.shop.service.ShopOrderExpiry;
import com.javaboard.shop.service.ShopSettings;
import com.javaboard.support.WebIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Members put products in the cart and order them by bank transfer, on the web and in the app. */
class ShopOrderWebTest extends WebIntegrationTest {

    private static final String PASSWORD = "Member!pass1";

    @Autowired private ShopCategoryRepository categories;
    @Autowired private ShopProductRepository products;
    @Autowired private ShopCartItemRepository cartItems;
    @Autowired private ShopOrderRepository orders;
    @Autowired private ShopConsentRepository consents;
    @Autowired private ShopSettings settings;
    @Autowired private ShopOrderExpiry expiry;
    @Autowired private ShopMemberDataCleaner cleaner;
    @Autowired private TransactionTemplate transaction;

    private ShopProduct server;
    private ShopProduct memory;

    @BeforeEach
    void catalog() {
        var category = categories.save(new ShopCategory("서버", 1));
        server = new ShopProduct(category.getId(), "주문용 1U 서버", "설명", 1_000_000, 0, 3);
        server.offerInstallation(100_000L);
        server = products.save(server);
        memory = products.save(new ShopProduct(category.getId(), "주문용 메모리", "설명", 50_000, 3_000, 10));
        settings.set(ShopSettings.BANK_ACCOUNT, "시험은행 000-000 (예금주 시험)");
    }

    @Test
    void aMemberOrdersTheCartByBankTransferOnTheWeb() throws Exception {
        var user = "shop-web-buyer";
        members().member(user, PASSWORD, "웹구매자");
        assertThat(post(user, "/shop/cart", Map.of("productId", server.getId().toString(), "install", "true",
                "quantity", "1")).statusCode()).isEqualTo(302);
        post(user, "/shop/cart", Map.of("productId", memory.getId().toString(), "quantity", "2"));

        var cart = send(request("/shop/cart", user, PASSWORD));
        assertThat(cart.body()).contains("주문용 1U 서버", "설치까지", "주문용 메모리", "1,203,000원");

        var form = send(request("/shop/order", user, PASSWORD));
        assertThat(form.body()).contains("주문서", "설치 희망일".substring(0, 2), "동의 (첫 주문 때 한 번)");

        var placed = post(user, "/shop/orders", orderFields(true));
        assertThat(placed.statusCode()).isEqualTo(302);
        var location = placed.headers().firstValue(HttpHeaders.LOCATION).orElseThrow();
        var detail = send(request(location.replaceFirst("^https?://[^/]+", ""), user, PASSWORD));
        assertThat(detail.body()).contains("주문이 접수되었습니다", "1,203,000원", "시험은행 000-000", "입금 대기");

        var userId = members().id(user);
        assertThat(cartItems.countByUserId(userId)).isZero();
        assertThat(consents.existsById(userId)).isTrue();
        assertThat(products.findById(server.getId()).orElseThrow().getStock()).isEqualTo(2);
        assertThat(products.findById(memory.getId()).orElseThrow().getStock()).isEqualTo(8);
        var order = orders.findByUserIdOrderByIdDesc(userId).getFirst();
        assertThat(order.getTotal()).isEqualTo(1_203_000);
        assertThat(order.getShippingTotal()).isEqualTo(3_000);

        // The consent is asked once; the kept address fills the next form.
        post(user, "/shop/cart", Map.of("productId", memory.getId().toString(), "quantity", "1"));
        assertThat(send(request("/shop/order", user, PASSWORD)).body())
                .doesNotContain("동의 (첫 주문 때 한 번)").contains("서울시 시험로 1");
        assertThat(send(request("/shop/orders", user, PASSWORD)).body()).contains("주문용 1U 서버 외 1건");
    }

    @Test
    void aWrongFormOrdersNothingAndSaysWhy() throws Exception {
        var user = "shop-web-wrong";
        members().member(user, PASSWORD, "틀린주문");
        post(user, "/shop/cart", Map.of("productId", server.getId().toString(), "install", "true"));
        var fields = orderFields(true);
        fields.put("postcode", "12");
        var refused = post(user, "/shop/orders", fields);
        assertThat(refused.statusCode()).isEqualTo(200);
        assertThat(refused.body()).contains("우편번호 5자리를 입력해 주세요.");
        fields = orderFields(true);
        fields.remove("agree");
        assertThat(post(user, "/shop/orders", fields).body()).contains("동의해 주세요");
        assertThat(orders.findByUserIdOrderByIdDesc(members().id(user))).isEmpty();
        assertThat(products.findById(server.getId()).orElseThrow().getStock()).isEqualTo(3);
    }

    @Test
    void anUnpaidOrderCanBeCanceledByItsMemberOnlyAndExpiresByItself() throws Exception {
        var user = "shop-web-cancel";
        var other = "shop-web-other";
        members().member(user, PASSWORD, "취소회원");
        members().member(other, PASSWORD, "남의회원");
        post(user, "/shop/cart", Map.of("productId", memory.getId().toString(), "quantity", "4"));
        post(user, "/shop/orders", orderFields(false));
        var order = orders.findByUserIdOrderByIdDesc(members().id(user)).getFirst();
        assertThat(products.findById(memory.getId()).orElseThrow().getStock()).isEqualTo(6);

        assertThat(post(other, "/shop/orders/" + order.getId() + "/cancel", Map.of()).statusCode()).isEqualTo(404);
        assertThat(send(request("/shop/orders/" + order.getId(), other, PASSWORD)).statusCode()).isEqualTo(404);
        post(user, "/shop/orders/" + order.getId() + "/cancel", Map.of());
        assertThat(orders.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELED);
        assertThat(products.findById(memory.getId()).orElseThrow().getStock()).isEqualTo(10);

        post(user, "/shop/cart", Map.of("productId", memory.getId().toString(), "quantity", "1"));
        post(user, "/shop/orders", orderFields(false));
        var unpaid = orders.findByUserIdOrderByIdDesc(members().id(user)).getFirst();
        jdbcTemplate.update("update shop_orders set deposit_due_at = ? where id = ?",
                java.sql.Timestamp.from(java.time.Instant.now().minusSeconds(60)), unpaid.getId());
        assertThat(expiry.cancelUnpaid()).isEqualTo(1);
        assertThat(orders.findById(unpaid.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELED);
        assertThat(products.findById(memory.getId()).orElseThrow().getStock()).isEqualTo(10);
    }

    @Test
    void visitorsAreAskedToSignInAndAPurgedMemberLeavesOrdersWithoutTheAccount() throws Exception {
        var visitor = send(htmlRequest("/shop/cart"));
        assertThat(visitor.statusCode()).isEqualTo(302);
        assertThat(visitor.headers().firstValue(HttpHeaders.LOCATION).orElseThrow()).contains("/login");

        var user = "shop-purged";
        members().member(user, PASSWORD, "지울회원");
        post(user, "/shop/cart", Map.of("productId", memory.getId().toString(), "quantity", "1"));
        post(user, "/shop/orders", orderFields(false));
        post(user, "/shop/cart", Map.of("productId", memory.getId().toString(), "quantity", "1"));
        var userId = members().id(user);
        var orderId = orders.findByUserIdOrderByIdDesc(userId).getFirst().getId();
        transaction.executeWithoutResult(status -> cleaner.clean(userId));
        assertThat(cartItems.countByUserId(userId)).isZero();
        assertThat(consents.existsById(userId)).isFalse();
        assertThat(orders.findById(orderId).orElseThrow().getUserId()).isNull();
    }

    @Test
    void theAppUsesTheSameCartAndOrders() throws Exception {
        var user = "shop-app-buyer";
        members().member(user, PASSWORD, "앱구매자");
        var token = appToken(user, PASSWORD);
        var added = appCall("POST", "/api/v1/shop/cart", token,
                "{\"productId\":" + server.getId() + ",\"install\":true,\"quantity\":1}");
        assertThat(added.statusCode()).isEqualTo(200);
        assertThat(added.body()).contains("\"total\":1100000");
        assertThat(appCall("GET", "/api/v1/shop/order-form", token, null).body()).contains("\"consentNeeded\":true");

        var tomorrow = LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(2);
        var order = """
                {"name":"앱 받는 분","phone":"010-1234-5678","postcode":"06000","address1":"서울시 앱로 1",
                 "installDate":"%s","depositorName":"앱입금","keepAddress":false,"agree":true}""".formatted(tomorrow);
        var key = java.util.UUID.randomUUID().toString();
        var placed = placeWithKey(token, key, order);
        assertThat(placed.statusCode()).isEqualTo(201);
        assertThat(placed.body()).contains("\"status\":\"AWAITING_DEPOSIT\"", "\"total\":1100000", "\"cancelable\":true");
        // Sent again with the same key (no answer reached the app): the same order, not a second one.
        var again = placeWithKey(token, key, order);
        assertThat(again.statusCode()).isEqualTo(201);
        assertThat(com.jayway.jsonpath.JsonPath.<Integer>read(again.body(), "$.id"))
                .isEqualTo(com.jayway.jsonpath.JsonPath.<Integer>read(placed.body(), "$.id"));
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM shop_orders WHERE user_id = ?", Integer.class,
                members().id(user))).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT answer FROM request_keys WHERE request = 'shop-order'",
                String.class)).doesNotContain("010-1234-5678", "앱로");
        assertThat(appCall("GET", "/api/v1/shop/orders", token, null).body()).contains("주문용 1U 서버");
        assertThat(appCall("GET", "/api/v1/shop/cart", null, null).statusCode()).isEqualTo(401);
    }

    private HttpResponse<String> placeWithKey(String token, String key, String body) throws Exception {
        return send(request("/api/v1/shop/orders").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header(HttpHeaders.CONTENT_TYPE, "application/json").header(RequestKeys.HEADER, key)
                .POST(HttpRequest.BodyPublishers.ofString(body)));
    }

    private Map<String, String> orderFields(boolean installation) {
        var fields = new LinkedHashMap<String, String>();
        fields.put("name", "받는 분");
        fields.put("phone", "010-0000-0000");
        fields.put("postcode", "06000");
        fields.put("address1", "서울시 시험로 1");
        fields.put("address2", "3층");
        if (installation) {
            fields.put("installDate", LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(3).toString());
            fields.put("installRequest", "서버실");
        }
        fields.put("depositorName", "입금자");
        fields.put("keepAddress", "true");
        fields.put("agree", "true");
        return fields;
    }

    private HttpResponse<String> post(String user, String path, Map<String, String> fields) throws Exception {
        var body = fields.entrySet().stream().map(entry -> URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8)
                + "=" + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8)).collect(Collectors.joining("&"));
        var request = request(path, user, PASSWORD).header(HttpHeaders.CONTENT_TYPE, "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        return send(withCsrf(request, user, PASSWORD));
    }
}
