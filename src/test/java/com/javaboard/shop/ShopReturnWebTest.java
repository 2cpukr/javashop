package com.javaboard.shop;

import com.javaboard.domain.security.AdminRole;
import com.javaboard.service.member.idle.IdleMemberKeeper;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.domain.ReturnStatus;
import com.javaboard.shop.domain.ShopCarrier;
import com.javaboard.shop.domain.ShopCategory;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.repository.ShopCarrierRepository;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import com.javaboard.shop.repository.ShopRefundAccountRepository;
import com.javaboard.shop.repository.ShopReturnRepository;
import com.javaboard.shop.service.ShopMemberDataCleaner;
import com.javaboard.shop.service.ShopRefundAccountExpiry;
import com.javaboard.shop.service.ShopReturnPolicy;
import com.javaboard.shop.service.ShopSettings;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 반품·교환·취소: members ask on the order page (received products within the shop's days, a paid order not sent
 * yet), the shop takes, refuses, receives and refunds them, and refund accounts are audited and deleted in time.
 * Usernames start with "shop-ret-".
 */
class ShopReturnWebTest extends ShopWebTest {

    private static final String ADMIN_PASSWORD = "Admin!pass12";

    @Autowired private ShopCategoryRepository categories;
    @Autowired private ShopProductRepository products;
    @Autowired private ShopOrderRepository orders;
    @Autowired private ShopOrderItemRepository orderItems;
    @Autowired private ShopCarrierRepository carriers;
    @Autowired private ShopReturnRepository returns;
    @Autowired private ShopRefundAccountRepository accounts;
    @Autowired private ShopRefundAccountExpiry expiry;
    @Autowired private ShopMemberDataCleaner cleaner;
    @Autowired private IdleMemberKeeper idleKeeper;
    @Autowired private ShopSettings settings;
    @Autowired private TransactionTemplate transaction;

    private ShopProduct server;
    private ShopProduct ssd;
    private ShopCarrier cj;

    @BeforeEach
    void catalog() {
        var category = categories.save(new ShopCategory("반품 분류", 1));
        server = new ShopProduct(category.getId(), "반품 1U 서버", "설명", 1_000_000, 0, 10);
        server.offerInstallation(100_000L);
        server = products.save(server);
        ssd = products.save(new ShopProduct(category.getId(), "반품 SSD", "설명", 90_000, 3_000, 10));
        cj = carriers.save(new ShopCarrier("반품택배", "https://example.com/t?n={송장}", 9));
        settings.set(ShopReturnPolicy.SHIPPING, "3000");
    }

    @AfterEach
    void defaults() {
        jdbcTemplate.update("DELETE FROM shop_settings WHERE setting_key LIKE 'shop.return.%'");
    }

    @Test
    void aMemberReturnsAReceivedProductAndIsRefunded() throws Exception {
        var user = "shop-ret-buyer";
        var admin = admin("shop-ret-admin1");
        var orderId = deliveredOrder(user, admin);
        var detail = page("/shop/orders/" + orderId, user, MEMBER_PASSWORD).body();
        assertThat(detail).contains("반품·교환·취소", "받은 날부터 7일 안에", "왕복 배송비 6,000원", "반품 신청", "교환 신청")
                .doesNotContain("취소 요청</a>");
        var form = page("/shop/orders/" + orderId + "/returns/new?kind=RETURN", user, MEMBER_PASSWORD).body();
        assertThat(form).contains("반품 SSD × 2", "180,000원", "단순 변심", "환불 받을 계좌").doesNotContain("반품 1U 서버 × 1");

        var fields = returnFields("RETURN", item(orderId, ssd), "CHANGE_OF_MIND");
        fields.put("accountNumber", "abc");
        assertThat(post(user, "/shop/orders/" + orderId + "/returns", fields).body()).contains("계좌 번호를 숫자로 입력해 주세요.");
        fields.put("accountNumber", "110-123-456789");
        assertThat(post(user, "/shop/orders/" + orderId + "/returns", fields).statusCode()).isEqualTo(302);
        var asked = returns.findByOrderIdOrderById(orderId).getFirst();
        assertThat(asked.expectedRefund()).isEqualTo(174_000);
        assertThat(page("/shop/orders/" + orderId, user, MEMBER_PASSWORD).body())
                .contains("접수 대기", "예상 환불 금액 174,000원 (반품 배송비 6,000원 뺌)", "반품 SSD × 2 반품을 신청했어요")
                .doesNotContain("반품 신청</a>");

        assertThat(page("/shop-admin/shop-orders?status=RETURNS", admin, ADMIN_PASSWORD).body())
                .contains("반품·교환·취소 요청", "반품 1U 서버 외 1건");
        var info = sendJson("POST", "/api/admin/shop/orders/" + orderId + "/info", admin, ADMIN_PASSWORD, "").body();
        assertThat(info).contains("\"kindLabel\":\"반품\"", "\"expectedRefund\":174000", "\"account\":true")
                .doesNotContain("110-123-456789");

        var base = "/api/admin/shop/returns/" + asked.getId();
        assertThat(sendJson("POST", base + "/refund", admin, ADMIN_PASSWORD, "{}").statusCode()).isEqualTo(409);
        assertThat(sendJson("POST", base + "/accept", admin, ADMIN_PASSWORD,
                "{\"carrierId\":" + cj.getId() + ",\"invoice\":\"R-1\"}").statusCode()).isEqualTo(204);
        assertThat(sendJson("POST", base + "/arrived", admin, ADMIN_PASSWORD, "").statusCode()).isEqualTo(204);
        assertThat(sendJson("POST", base + "/account", admin, ADMIN_PASSWORD, "").body()).contains("110-123-456789");
        assertThat(sendJson("POST", base + "/refund", admin, ADMIN_PASSWORD, "{\"amount\":9999999,\"restock\":true}")
                .statusCode()).isEqualTo(400);
        var stock = products.findById(ssd.getId()).orElseThrow().getStock();
        assertThat(sendJson("POST", base + "/refund", admin, ADMIN_PASSWORD, "{\"amount\":174000,\"restock\":true}")
                .statusCode()).isEqualTo(204);
        assertThat(products.findById(ssd.getId()).orElseThrow().getStock()).isEqualTo(stock + 2);
        assertThat(returns.findById(asked.getId()).orElseThrow().getStatus()).isEqualTo(ReturnStatus.REFUNDED);

        assertThat(page("/shop/orders/" + orderId, user, MEMBER_PASSWORD).body()).contains("환불 완료",
                "환불한 금액 174,000원", "반품 신청이 접수됐어요. 회수 기사가 방문해요 (반품택배)", "돌려보낸 상품이 도착했어요",
                "174,000원을 환불했어요");
        assertThat(jdbcTemplate.queryForList("SELECT action FROM shop_audit_logs WHERE target_id = ? AND action LIKE 'SHOP_RE%'"
                // Asking has the order's id, which may be the same number.
                + " AND action <> 'SHOP_RETURN_REQUEST' ORDER BY id", String.class, asked.getId().toString())).containsExactly("SHOP_RETURN_ACCEPT",
                "SHOP_RETURN_ARRIVED", "SHOP_REFUND_ACCOUNT_VIEW", "SHOP_RETURN_REFUND");

        var account = accounts.findById(asked.getId()).orElseThrow();
        assertThat(account.getDeleteAfter()).isAfter(Instant.now().plus(29, ChronoUnit.DAYS));
        jdbcTemplate.update("UPDATE shop_refund_accounts SET delete_after = ? WHERE return_id = ?",
                Timestamp.from(Instant.now().minusSeconds(60)), asked.getId());
        assertThat(expiry.deleteExpired()).isEqualTo(1);
        assertThat(sendJson("POST", base + "/account", admin, ADMIN_PASSWORD, "").statusCode()).isEqualTo(404);
    }

    @Test
    void anExchangeIsRefusedWithAReasonThenAskedAgainAndSent() throws Exception {
        var user = "shop-ret-swapper";
        var admin = admin("shop-ret-admin2");
        var orderId = deliveredOrder(user, admin);
        var item = item(orderId, ssd);
        assertThat(post(user, "/shop/orders/" + orderId + "/returns", returnFields("EXCHANGE", item, "DEFECT")).statusCode())
                .isEqualTo(302);
        var first = returns.findByOrderIdOrderById(orderId).getFirst();
        assertThat(first.getReturnShipping()).isZero();
        assertThat(accounts.findById(first.getId())).isEmpty();
        var base = "/api/admin/shop/returns/" + first.getId();
        assertThat(sendJson("POST", base + "/reject", admin, ADMIN_PASSWORD, "{\"reason\":\" \"}").statusCode()).isEqualTo(400);
        assertThat(sendJson("POST", base + "/reject", admin, ADMIN_PASSWORD, "{\"reason\":\"사진으로 불량이 보이지 않아요\"}")
                .statusCode()).isEqualTo(204);
        assertThat(page("/shop/orders/" + orderId, user, MEMBER_PASSWORD).body())
                .contains("거절 이유: 사진으로 불량이 보이지 않아요", "교환 신청을 받을 수 없어요", "교환 신청</a>");

        assertThat(post(user, "/shop/orders/" + orderId + "/returns", returnFields("EXCHANGE", item, "WRONG_ITEM")).statusCode())
                .isEqualTo(302);
        var second = returns.findByOrderIdOrderById(orderId).getLast();
        assertThat(post(user, "/shop/orders/" + orderId + "/returns", returnFields("RETURN", item, "DEFECT")).body())
                .contains("돌려보낼 상품을 골라 주세요");
        var next = "/api/admin/shop/returns/" + second.getId();
        assertThat(sendJson("POST", next + "/accept", admin, ADMIN_PASSWORD, "{}").statusCode()).isEqualTo(204);
        assertThat(sendJson("POST", next + "/exchanged", admin, ADMIN_PASSWORD, "").statusCode()).isEqualTo(409);
        assertThat(sendJson("POST", next + "/arrived", admin, ADMIN_PASSWORD, "").statusCode()).isEqualTo(204);
        assertThat(sendJson("POST", next + "/exchanged", admin, ADMIN_PASSWORD, "").statusCode()).isEqualTo(204);
        assertThat(page("/shop/orders/" + orderId, user, MEMBER_PASSWORD).body()).contains("교환 끝", "교환 상품을 보냈어요");
    }

    @Test
    void aPaidOrderIsCanceledOnRequestAndRefunded() throws Exception {
        var user = "shop-ret-canceler";
        var admin = admin("shop-ret-admin3");
        var orderId = order(user);
        assertThat(page("/shop/orders/" + orderId + "/returns/new?kind=CANCEL", user, MEMBER_PASSWORD).statusCode())
                .isEqualTo(302);
        advance(admin, orderId, "PAID");
        assertThat(page("/shop/orders/" + orderId, user, MEMBER_PASSWORD).body()).contains("취소 요청</a>")
                .doesNotContain("반품 신청</a>");
        var fields = new LinkedHashMap<String, String>();
        fields.put("kind", "CANCEL");
        fields.put("bank", "시험은행");
        fields.put("accountNumber", "110-123-456789");
        fields.put("holder", "홍길동");
        assertThat(post(user, "/shop/orders/" + orderId + "/returns", fields).statusCode()).isEqualTo(302);
        assertThat(post(user, "/shop/orders/" + orderId + "/returns", fields).body()).contains("취소 요청은 입금 확인 뒤");
        var asked = returns.findByOrderIdOrderById(orderId).getFirst();
        var total = orders.findById(orderId).orElseThrow().getTotal();
        assertThat(asked.getGoods()).isEqualTo(total);
        var stock = products.findById(ssd.getId()).orElseThrow().getStock();
        var base = "/api/admin/shop/returns/" + asked.getId();
        assertThat(sendJson("POST", base + "/accept", admin, ADMIN_PASSWORD, "{}").statusCode()).isEqualTo(409);
        assertThat(sendJson("POST", base + "/refund", admin, ADMIN_PASSWORD, "{\"amount\":" + total + "}").statusCode())
                .isEqualTo(204);
        assertThat(orders.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELED);
        assertThat(products.findById(ssd.getId()).orElseThrow().getStock()).isEqualTo(stock + 2);
        assertThat(page("/shop/orders/" + orderId, user, MEMBER_PASSWORD).body()).contains("취소를 요청했어요", "주문이 취소됐어요");
    }

    @Test
    void productsReceivedTooLongAgoCannotGoBackAndTheAppAsksTheSame() throws Exception {
        var user = "shop-ret-late";
        var admin = admin("shop-ret-admin4");
        var orderId = deliveredOrder(user, admin);
        var token = appToken(user, MEMBER_PASSWORD);
        var options = appCall("GET", "/api/v1/shop/orders/" + orderId + "/returns", token, null).body();
        assertThat(JsonPath.<Integer>read(options, "$.lines.length()")).isEqualTo(1);
        assertThat(options).contains("\"days\":7", "\"shipping\":3000");
        var created = appCall("POST", "/api/v1/shop/orders/" + orderId + "/returns", token,
                "{\"kind\":\"RETURN\",\"items\":[" + item(orderId, ssd) + "],\"reason\":\"DAMAGED\",\"bank\":\"은행\","
                        + "\"accountNumber\":\"1234567\",\"holder\":\"앱\"}");
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(appCall("GET", "/api/v1/shop/orders/" + orderId + "/returns", otherToken(), null)
                .statusCode()).isEqualTo(404);

        var later = deliveredOrder("shop-ret-late2", admin);
        jdbcTemplate.update("UPDATE shop_shipments SET delivered_at = ? WHERE order_id = ?",
                Timestamp.from(Instant.now().minus(9, ChronoUnit.DAYS)), later);
        assertThat(page("/shop/orders/" + later, "shop-ret-late2", MEMBER_PASSWORD).body()).doesNotContain("반품 신청</a>");
        assertThat(post("shop-ret-late2", "/shop/orders/" + later + "/returns",
                returnFields("EXCHANGE", item(later, ssd), "DEFECT")).body()).contains("받은 날부터 7일 안의 상품만");

        transaction.executeWithoutResult(status -> cleaner.clean(members().id(user)));
        assertThat(accounts.findById(JsonPath.<Integer>read(created.body(), "$.id").longValue())).isEmpty();
    }

    @Test
    void theRulesAreWrittenInTheShopSettingsAndShownToEveryone() throws Exception {
        var admin = admin("shop-ret-admin5");
        var path = "/api/admin/shop/settings/returns";
        assertThat(sendJson("PUT", path, admin, ADMIN_PASSWORD, "{\"days\":0,\"shipping\":3000}").statusCode()).isEqualTo(400);
        assertThat(sendJson("PUT", path, admin, ADMIN_PASSWORD,
                "{\"days\":14,\"shipping\":4000,\"address\":\"서울시 반품로 1\",\"guide\":\"포장을 뜯으면 반품이 어려워요.\"}")
                .statusCode()).isEqualTo(204);
        assertThat(audits("SHOP_SETTINGS_UPDATE")).isGreaterThanOrEqualTo(4);
        assertThat(page("/shop-admin/shop-settings", admin, ADMIN_PASSWORD).body()).contains("반품·교환·환불", "서울시 반품로 1");
        var policy = send(request("/shop/returns-policy"));
        assertThat(policy.statusCode()).isEqualTo(200);
        assertThat(policy.body()).contains("받은 날(배송 완료)부터 14일", "편도 4,000원", "서울시 반품로 1", "포장을 뜯으면 반품이 어려워요.");
    }

    @Test
    void returnsAskedOneByOneNeverGiveBackMoreThanWasPaid() throws Exception {
        var admin = admin("shop-ret-admin-split");
        var user = "shop-ret-split";
        members().member(user, MEMBER_PASSWORD, "나눠반품");
        var ram = products.save(new ShopProduct(ssd.getCategoryId(), "반품 램", "설명", 30_000, 3_000, 10));
        post(user, "/shop/cart", Map.of("productId", ssd.getId().toString(), "quantity", "1"));
        post(user, "/shop/cart", Map.of("productId", ram.getId().toString(), "quantity", "1"));
        var today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
        var coupon = sendJson("POST", "/api/admin/shop/coupons", admin, ADMIN_PASSWORD, """
                {"source":"ZONE","name":"나눠 반품 쿠폰","kind":"ORDER","rate":false,"amount":60000,"roundUnit":1,
                 "startsOn":"%s","endsOn":"%s","validDays":7}""".formatted(today.minusDays(1), today.plusDays(10)));
        assertThat(coupon.statusCode()).as(coupon.body()).isEqualTo(201);
        var couponId = JsonPath.<Integer>read(coupon.body(), "$.id").toString();
        post(user, "/shop/coupons/" + couponId + "/take", Map.of());
        var fields = orderFields(false);
        fields.put("orderCoupon", couponId);
        assertThat(post(user, "/shop/orders", fields).statusCode()).isEqualTo(302);
        var order = orders.findByUserIdOrderByIdDesc(members().id(user)).getFirst();
        assertThat(order.getDiscountTotal()).isEqualTo(60_000);
        var orderId = order.getId();
        advance(admin, orderId, "PAID");
        var sent = sendJson("POST", "/api/admin/shop/orders/" + orderId + "/shipments", admin, ADMIN_PASSWORD,
                "{\"carrierId\":" + cj.getId() + ",\"invoice\":\"SPLIT\",\"itemIds\":[" + item(orderId, ssd) + ","
                        + item(orderId, ram) + "]}");
        sendJson("POST", "/api/admin/shop/orders/" + orderId + "/shipments/" + JsonPath.<Integer>read(sent.body(), "$.id")
                + "/delivered", admin, ADMIN_PASSWORD, "");

        // 120,000 won of goods with 60,000 off: each product is worth half its price, together what was paid for them.
        assertThat(page("/shop/orders/" + orderId + "/returns/new?kind=RETURN", user, MEMBER_PASSWORD).body())
                .contains("data-amount=\"45000\"", "data-amount=\"15000\"");
        assertThat(refundOf(orderId, ssd, user, admin, "{}")).isEqualTo(45_000);
        post(user, "/shop/orders/" + orderId + "/returns", returnFields("RETURN", item(orderId, ram), "DEFECT"));
        var last = returns.findByOrderIdOrderById(orderId).getLast();
        var base = "/api/admin/shop/returns/" + last.getId();
        sendJson("POST", base + "/accept", admin, ADMIN_PASSWORD, "{}");
        sendJson("POST", base + "/arrived", admin, ADMIN_PASSWORD, "");
        var left = order.getTotal() - 45_000;
        var tooMuch = sendJson("POST", base + "/refund", admin, ADMIN_PASSWORD, "{\"amount\":" + (left + 1) + "}");
        assertThat(tooMuch.statusCode()).isEqualTo(400);
        assertThat(tooMuch.body()).contains("이미 환불한 금액을 빼고");
        assertThat(sendJson("POST", base + "/refund", admin, ADMIN_PASSWORD, "{}").statusCode()).isEqualTo(204);
        assertThat(returns.findById(last.getId()).orElseThrow().getRefundAmount()).isEqualTo(15_000);
    }

    /** Asks {@code product} back and refunds it; returns the refund. */
    private long refundOf(Long orderId, ShopProduct product, String user, String admin, String decision) throws Exception {
        post(user, "/shop/orders/" + orderId + "/returns", returnFields("RETURN", item(orderId, product), "DEFECT"));
        var asked = returns.findByOrderIdOrderById(orderId).getLast();
        var base = "/api/admin/shop/returns/" + asked.getId();
        sendJson("POST", base + "/accept", admin, ADMIN_PASSWORD, "{}");
        sendJson("POST", base + "/arrived", admin, ADMIN_PASSWORD, "");
        assertThat(sendJson("POST", base + "/refund", admin, ADMIN_PASSWORD, decision).statusCode()).isEqualTo(204);
        return returns.findById(asked.getId()).orElseThrow().getRefundAmount();
    }

    private Map<String, String> returnFields(String kind, Long item, String reason) {
        var fields = new LinkedHashMap<String, String>();
        fields.put("kind", kind);
        fields.put("items", item.toString());
        fields.put("reason", reason);
        fields.put("detail", "포장을 뜯지 않았어요");
        fields.put("bank", "시험은행");
        fields.put("accountNumber", "110-123-456789");
        fields.put("holder", "홍길동");
        return fields;
    }

    private String otherToken() throws Exception {
        members().member("shop-ret-other", MEMBER_PASSWORD, "반품남");
        return appToken("shop-ret-other", MEMBER_PASSWORD);
    }

    private long audits(String action) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM shop_audit_logs WHERE action LIKE ?", Long.class, action);
    }

    private String admin(String username) {
        members().admin(username, ADMIN_PASSWORD, AdminRole.SUPER_ADMIN);
        return username;
    }

    /** A member's order of the server with installation and two SSDs (not paid yet). */
    private Long order(String user) throws Exception {
        members().member(user, MEMBER_PASSWORD, user.replace("shop-ret-", "반품"));
        post(user, "/shop/cart", Map.of("productId", server.getId().toString(), "install", "true", "quantity", "1"));
        post(user, "/shop/cart", Map.of("productId", ssd.getId().toString(), "quantity", "2"));
        assertThat(post(user, "/shop/orders", orderFields(true)).statusCode()).isEqualTo(302);
        return orders.findByUserIdOrderByIdDesc(members().id(user)).getFirst().getId();
    }

    /** {@link #order} paid, the SSDs sent and delivered today. */
    /** Members who stopped coming are purged by javaboard, and the refund account with them. */
    @Test
    void anIdleMemberStaysWhileAnOrderOrAReturnIsOpen() throws Exception {
        var user = "shop-ret-idle";
        var orderId = deliveredOrder(user, admin("shop-ret-admin-idle"));
        var id = members().id(user);
        assertThat(keptWhenIdle(id)).as("an order under way").containsExactly(id);

        jdbcTemplate.update("UPDATE shop_orders SET status = 'DONE', closed_at = ? WHERE id = ?",
                Timestamp.from(Instant.now()), orderId);
        assertThat(keptWhenIdle(id)).as("a finished order").isEmpty();

        var fields = returnFields("RETURN", item(orderId, ssd), "CHANGE_OF_MIND");
        fields.put("accountNumber", "110-123-456789");
        assertThat(post(user, "/shop/orders/" + orderId + "/returns", fields).statusCode()).isEqualTo(302);
        assertThat(keptWhenIdle(id)).as("a return to handle").containsExactly(id);

        jdbcTemplate.update("UPDATE shop_returns SET status = 'REFUNDED' WHERE order_id = ?", orderId);
        assertThat(keptWhenIdle(id)).as("refunded").isEmpty();
    }

    private Set<Long> keptWhenIdle(Long id) {
        return idleKeeper.kept(List.of(id, -1L), Instant.now());
    }

    private Long deliveredOrder(String user, String admin) throws Exception {
        var orderId = order(user);
        advance(admin, orderId, "PAID");
        advance(admin, orderId, "PREPARING");
        var sent = sendJson("POST", "/api/admin/shop/orders/" + orderId + "/shipments", admin, ADMIN_PASSWORD,
                "{\"carrierId\":" + cj.getId() + ",\"invoice\":\"S-" + orderId + "\",\"itemIds\":[" + item(orderId, ssd) + "]}");
        var shipmentId = JsonPath.<Integer>read(sent.body(), "$.id");
        assertThat(sendJson("POST", "/api/admin/shop/orders/" + orderId + "/shipments/" + shipmentId + "/delivered",
                admin, ADMIN_PASSWORD, "").statusCode()).isEqualTo(204);
        return orderId;
    }

    private Long item(Long orderId, ShopProduct product) {
        return orderItems.findByOrderIdOrderById(orderId).stream()
                .filter(one -> product.getId().equals(one.getProductId())).findFirst().orElseThrow().getId();
    }

    private void advance(String admin, Long orderId, String status) throws Exception {
        assertThat(sendJson("PUT", "/api/admin/shop/orders/" + orderId + "/status", admin, ADMIN_PASSWORD,
                "{\"status\":\"" + status + "\"}").statusCode()).isEqualTo(204);
    }
}
