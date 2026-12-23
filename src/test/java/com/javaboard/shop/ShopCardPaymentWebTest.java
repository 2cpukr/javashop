package com.javaboard.shop;

import com.javaboard.domain.security.AdminRole;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.domain.PaymentMethod;
import com.javaboard.shop.domain.ShopCategory;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.repository.ShopPaymentRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import com.javaboard.shop.repository.ShopReturnRepository;
import com.javaboard.shop.service.ShopOrderExpiry;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Card payment through 토스페이먼츠, against a stand-in Toss on this machine: the order form offers it once the shop
 * turns it on, the pay page lets Toss's script in, the payment is approved only when the member comes back with the
 * order's own amount (and never after the order expired), and the shop's cancels and refunds cancel it at Toss.
 * Usernames start with "shop-card-".
 */
class ShopCardPaymentWebTest extends ShopWebTest {

    private static final java.util.concurrent.atomic.AtomicInteger ADMINS = new java.util.concurrent.atomic.AtomicInteger();
    private static final String ADMIN_PASSWORD = "Admin!pass12";
    private static final String SECRET = "test_sk_standInSecret1";
    private static final List<String> CALLS = new ArrayList<>();
    private static final HttpServer TOSS = startToss();

    @Autowired private ShopCategoryRepository categories;
    @Autowired private ShopProductRepository products;
    @Autowired private ShopOrderRepository orders;
    @Autowired private ShopPaymentRepository payments;
    @Autowired private ShopReturnRepository returns;
    @Autowired private ShopOrderExpiry expiry;

    private ShopProduct server;
    private String admin;

    @DynamicPropertySource
    static void toss(DynamicPropertyRegistry registry) {
        registry.add("javashop.toss.api-url", () -> "http://127.0.0.1:" + TOSS.getAddress().getPort());
        registry.add("javashop.toss.secret-key", () -> SECRET);
    }

    @BeforeEach
    void shop() throws Exception {
        admin = "shop-card-admin" + ADMINS.incrementAndGet();
        members().admin(admin, ADMIN_PASSWORD, AdminRole.SUPER_ADMIN);
        var category = categories.save(new ShopCategory("카드 분류", 1));
        server = products.save(new ShopProduct(category.getId(), "카드 1U 서버", "설명", 1_000_000, 0, 10));
        synchronized (CALLS) {
            CALLS.clear();
        }
        assertThat(payment(true, "test_ck_standInClient1").statusCode()).isEqualTo(204);
    }

    @AfterEach
    void turnOff() throws Exception {
        payment(false, "").statusCode();
    }

    @Test
    void aCardOrderIsPaidAtTossAndACancelRequestIsRefundedThere() throws Exception {
        var user = "shop-card-payer";
        members().member(user, MEMBER_PASSWORD, "카드결제");
        assertThat(cart(user)).contains("카드·간편결제", "토스페이먼츠 결제 창에서");
        var placed = post(user, "/shop/orders", cardOrder());
        var order = orders.findByUserIdOrderByIdDesc(members().id(user)).getFirst();
        assertThat(placed.headers().firstValue("Location").orElseThrow()).endsWith("/shop/orders/" + order.getId() + "/pay");
        assertThat(order.getPaymentMethod()).isEqualTo(PaymentMethod.CARD);
        assertThat(order.getDepositorName()).isNull();
        assertThat(order.getCashReceipt()).isNull();
        assertThat(order.getDepositDueAt()).isBefore(Instant.now().plus(Duration.ofMinutes(31)));
        // Not a bank order: no deposit notice in the header, and the shop cannot mark it paid by hand.
        assertThat(page("/shop/orders/" + order.getId(), user, MEMBER_PASSWORD).body()).contains("결제 대기", "결제하기")
                .doesNotContain("입금 안내");
        assertThat(sendJson("PUT", "/api/admin/shop/orders/" + order.getId() + "/status", admin, ADMIN_PASSWORD,
                "{\"status\":\"PAID\"}").statusCode()).isEqualTo(409);

        var pay = page("/shop/orders/" + order.getId() + "/pay", user, MEMBER_PASSWORD);
        assertThat(pay.statusCode()).isEqualTo(200);
        assertThat(pay.headers().firstValue("Content-Security-Policy").orElseThrow())
                .contains("script-src 'self' https://*.tosspayments.com", "frame-src 'self' https://*.tosspayments.com");
        var pgOrderId = payments.findById(order.getId()).orElseThrow().getPgOrderId();
        assertThat(pay.body()).contains("data-client-key=\"test_ck_standInClient1\"", "data-order-id=\"" + pgOrderId + "\"",
                "1,000,000원 결제하기", "/site-ui/shop/pay");

        // A changed amount is refused before Toss is asked; the order's amount is approved once, a reload is fine.
        assertThat(page(success("pay-key-1", pgOrderId, 1000), user, MEMBER_PASSWORD).body())
                .contains("결제 금액이 주문 금액과 다릅니다", "다시 결제하기");
        assertThat(calls()).isEmpty();
        var back = page(success("pay-key-1", pgOrderId, 1_000_000), user, MEMBER_PASSWORD);
        assertThat(back.headers().firstValue("Location").orElseThrow()).endsWith("/shop/orders/" + order.getId() + "?placed");
        assertThat(page(success("pay-key-1", pgOrderId, 1_000_000), user, MEMBER_PASSWORD).statusCode()).isEqualTo(302);
        assertThat(calls()).containsExactly("confirm Basic " + basic() + " pay-key-1 " + pgOrderId + " 1000000");
        assertThat(orders.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(page("/shop/orders/" + order.getId(), user, MEMBER_PASSWORD).body())
                .contains("결제 완료", "결제: 카드 (신한) · 승인 30012345", "https://dashboard.tosspayments.com/receipt", "결제했어요");
        assertThat(sendJson("POST", "/api/admin/shop/orders/" + order.getId() + "/info", admin, ADMIN_PASSWORD, "").body())
                .contains("\"card\":true", "\"company\":\"신한\"", "\"statusLabel\":\"결제 완료\"");

        // A cancel request asks no account; the refund cancels the payment at Toss.
        assertThat(page("/shop/orders/" + order.getId() + "/returns/new?kind=CANCEL", user, MEMBER_PASSWORD).body())
                .contains("카드 결제를 취소해 돌려드려요").doesNotContain("name=\"accountNumber\"");
        assertThat(post(user, "/shop/orders/" + order.getId() + "/returns", Map.of("kind", "CANCEL")).statusCode())
                .isEqualTo(302);
        var asked = returns.findByOrderIdOrderById(order.getId()).getFirst();
        assertThat(sendJson("POST", "/api/admin/shop/returns/" + asked.getId() + "/refund", admin, ADMIN_PASSWORD, "{}")
                .statusCode()).isEqualTo(204);
        assertThat(calls()).last().isEqualTo("cancel pay-key-1 1000000");
        assertThat(payments.findById(order.getId()).orElseThrow().getCanceledAmount()).isEqualTo(1_000_000);
        assertThat(orders.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELED);
        assertThat(products.findById(server.getId()).orElseThrow().getStock()).isEqualTo(10);
    }

    @Test
    void aVirtualAccountNobodyPaidIntoIsNotAPayment() throws Exception {
        var user = "shop-card-virtual";
        members().member(user, MEMBER_PASSWORD, "가상계좌");
        cart(user);
        post(user, "/shop/orders", cardOrder());
        var order = orders.findByUserIdOrderByIdDesc(members().id(user)).getFirst();
        page("/shop/orders/" + order.getId() + "/pay", user, MEMBER_PASSWORD);
        var pgOrderId = payments.findById(order.getId()).orElseThrow().getPgOrderId();
        assertThat(page(success("virtual-account", pgOrderId, 1_000_000), user, MEMBER_PASSWORD).body())
                .contains("나중에 입금하는 방법으로는 결제할 수 없습니다");
        assertThat(orders.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.AWAITING_DEPOSIT);
        assertThat(payments.findById(order.getId()).orElseThrow().approved()).isFalse();
        // The account is closed at Toss, so no money comes in for it later.
        assertThat(calls()).last().asString().startsWith("cancel virtual-account");
    }

    @Test
    void anExpiredOrRefusedPaymentIsNotApprovedAndTheShopsCancelGivesTheMoneyBack() throws Exception {
        var user = "shop-card-late";
        members().member(user, MEMBER_PASSWORD, "카드늦음");
        cart(user);
        post(user, "/shop/orders", cardOrder());
        var late = orders.findByUserIdOrderByIdDesc(members().id(user)).getFirst();
        page("/shop/orders/" + late.getId() + "/pay", user, MEMBER_PASSWORD);
        var latePg = payments.findById(late.getId()).orElseThrow().getPgOrderId();
        jdbcTemplate.update("update shop_orders set deposit_due_at = ? where id = ?",
                java.sql.Timestamp.from(Instant.now().minusSeconds(60)), late.getId());
        assertThat(expiry.cancelUnpaid()).isEqualTo(1);
        assertThat(page(success("pay-key-late", latePg, 1_000_000), user, MEMBER_PASSWORD).body())
                .contains("결제 시간이 지나 취소된 주문입니다");
        assertThat(page("/shop/orders/" + late.getId(), user, MEMBER_PASSWORD).body()).contains("결제하지 않아 주문이 취소됐어요");

        cart(user);
        post(user, "/shop/orders", cardOrder());
        var order = orders.findByUserIdOrderByIdDesc(members().id(user)).getFirst();
        page("/shop/orders/" + order.getId() + "/pay", user, MEMBER_PASSWORD);
        var pgOrderId = payments.findById(order.getId()).orElseThrow().getPgOrderId();
        assertThat(page(success("refuse-me", pgOrderId, 1_000_000), user, MEMBER_PASSWORD).body())
                .contains("카드사에서 거절했습니다.");
        assertThat(page(FAIL + "?code=PAY_PROCESS_CANCELED&message=" + enc("사용자가 결제를 취소했습니다.") + "&orderId=" + pgOrderId,
                user, MEMBER_PASSWORD).body()).contains("결제를 취소했어요.", "/shop/orders/" + order.getId() + "/pay");
        // Only the shop's own words are shown: the address could carry anyone's.
        assertThat(page(FAIL + "?code=OTHER&message=" + enc("가짜은행 000-000 계좌로 입금해 주세요"), user, MEMBER_PASSWORD).body())
                .contains("결제를 끝내지 못했어요.").doesNotContain("가짜은행");
        assertThat(orders.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.AWAITING_DEPOSIT);
        assertThat(calls()).containsExactly("confirm Basic " + basic() + " refuse-me " + pgOrderId + " 1000000");

        page(success("pay-key-2", pgOrderId, 1_000_000), user, MEMBER_PASSWORD);
        assertThat(sendJson("POST", "/api/admin/shop/orders/" + order.getId() + "/cancel", admin, ADMIN_PASSWORD, "")
                .statusCode()).isEqualTo(204);
        assertThat(calls()).last().isEqualTo("cancel pay-key-2 1000000");
        assertThat(orders.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELED);
    }

    @Test
    void theAppOpensTheWindowItselfAndSendsThePaymentKeyToBeApproved() throws Exception {
        var user = "shop-card-app";
        members().member(user, MEMBER_PASSWORD, "앱카드결제");
        var token = appToken(user, MEMBER_PASSWORD);
        assertThat(appCall("GET", "/api/v1/shop/order-form", token, null).body()).contains("\"cardReady\":true");
        appCall("POST", "/api/v1/shop/cart", token, "{\"productId\":" + server.getId() + ",\"quantity\":1}");
        var placed = appCall("POST", "/api/v1/shop/orders", token, """
                {"name":"받는 분","phone":"010-0000-0000","postcode":"06000","address1":"서울시 시험로 1","address2":"",
                 "keepAddress":false,"agree":true,"payment":"CARD"}""");
        assertThat(placed.statusCode()).as(placed.body()).isEqualTo(201);
        var order = orders.findByUserIdOrderByIdDesc(members().id(user)).getFirst();
        var start = appCall("GET", "/api/v1/shop/orders/" + order.getId() + "/pay", token, null);
        var pgOrderId = payments.findById(order.getId()).orElseThrow().getPgOrderId();
        assertThat(start.body()).contains("\"clientKey\":\"test_ck_standInClient1\"", "\"widget\":false",
                "\"orderId\":\"" + pgOrderId + "\"", "\"amount\":1000000", "js.tosspayments.com/v2/standard");
        assertThat(appCall("POST", "/api/v1/shop/orders/" + order.getId() + "/pay/confirm", token,
                "{\"paymentKey\":\"app-key-1\",\"orderId\":\"" + pgOrderId + "\",\"amount\":5}").statusCode()).isEqualTo(400);
        var paid = appCall("POST", "/api/v1/shop/orders/" + order.getId() + "/pay/confirm", token,
                "{\"paymentKey\":\"app-key-1\",\"orderId\":\"" + pgOrderId + "\",\"amount\":1000000}");
        assertThat(paid.body()).contains("\"status\":\"PAID\"", "\"paymentMethod\":\"CARD\"");
        assertThat(calls()).containsExactly("confirm Basic " + basic() + " app-key-1 " + pgOrderId + " 1000000");
    }

    @Test
    void cardIsOfferedOnlyWhenTurnedOnWithAKeyThatFitsTheSecret() throws Exception {
        var user = "shop-card-off";
        members().member(user, MEMBER_PASSWORD, "카드꺼짐");
        assertThat(payment(true, "live_ck_doesNotFit1").statusCode()).isEqualTo(204);
        assertThat(page("/shop-admin/shop-settings", admin, ADMIN_PASSWORD).body())
                .contains("카드 결제 (토스페이먼츠)", "들어 있음", "(시험 키)", "짝이 맞지 않아요").doesNotContain(SECRET);
        assertThat(cart(user)).doesNotContain("카드·간편결제");
        assertThat(post(user, "/shop/orders", cardOrder()).body()).contains("지금은 카드 결제를 쓸 수 없습니다");
        assertThat(payment(true, "pk_wrong").statusCode()).isEqualTo(400);
        assertThat(payment(true, "").statusCode()).isEqualTo(400);
    }

    private java.net.http.HttpResponse<String> payment(boolean enabled, String clientKey) throws Exception {
        return sendJson("PUT", "/api/admin/shop/settings/payment", admin, ADMIN_PASSWORD,
                "{\"enabled\":%s,\"clientKey\":\"%s\",\"waitMinutes\":30}".formatted(enabled, clientKey));
    }

    /** Puts the server in the cart and returns the order form. */
    private String cart(String user) throws Exception {
        post(user, "/shop/cart", Map.of("productId", server.getId().toString(), "quantity", "1"));
        return page("/shop/order", user, MEMBER_PASSWORD).body();
    }

    private static Map<String, String> cardOrder() {
        var fields = new LinkedHashMap<>(orderFields(false));
        fields.remove("depositorName");
        fields.put("payment", "CARD");
        fields.put("cashReceipt", "PERSONAL");
        fields.put("cashReceiptNumber", "01000000000");
        return fields;
    }

    private static final String FAIL = "/shop/pay/toss/fail";

    private static String success(String paymentKey, String pgOrderId, long amount) {
        return "/shop/pay/toss/success?paymentKey=" + paymentKey + "&orderId=" + pgOrderId + "&amount=" + amount;
    }

    private static String enc(String value) {
        return java.net.URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String basic() {
        return Base64.getEncoder().encodeToString((SECRET + ":").getBytes(StandardCharsets.UTF_8));
    }

    private static List<String> calls() {
        synchronized (CALLS) {
            return List.copyOf(CALLS);
        }
    }

    /** A stand-in for Toss: approves any payment key but "refuse-me" (card 신한), and cancels whatever is asked. */
    private static HttpServer startToss() {
        try {
            var toss = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            toss.createContext("/v1/payments/", exchange -> {
                var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                var path = exchange.getRequestURI().getPath();
                String answer;
                int status = 200;
                if (path.equals("/v1/payments/confirm")) {
                    var key = field(body, "paymentKey");
                    var orderId = field(body, "orderId");
                    var amount = number(body, "amount");
                    record("confirm " + exchange.getRequestHeaders().getFirst("Authorization") + " " + key + " "
                            + orderId + " " + amount);
                    if (key.equals("refuse-me")) {
                        status = 400;
                        answer = "{\"code\":\"REJECT_CARD_COMPANY\",\"message\":\"카드사에서 거절했습니다.\"}";
                    } else if (key.equals("virtual-account")) {
                        answer = """
                                {"paymentKey":"%s","orderId":"%s","totalAmount":%s,"method":"가상계좌","approvedAt":null,
                                 "status":"WAITING_FOR_DEPOSIT"}""".formatted(key, orderId, amount);
                    } else {
                        answer = """
                                {"paymentKey":"%s","orderId":"%s","totalAmount":%s,"method":"카드","status":"DONE",
                                 "approvedAt":"2026-12-23T19:42:00+09:00","card":{"issuerCode":"41","approveNo":"30012345"},
                                 "receipt":{"url":"https://dashboard.tosspayments.com/receipt/redirection?id=x"}}"""
                                .formatted(key, orderId, amount);
                    }
                } else {
                    var key = path.substring("/v1/payments/".length(), path.length() - "/cancel".length());
                    record("cancel " + key + " " + number(body, "cancelAmount"));
                    answer = "{\"paymentKey\":\"" + key + "\",\"status\":\"CANCELED\"}";
                }
                var bytes = answer.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            toss.start();
            return toss;
        } catch (IOException failed) {
            throw new IllegalStateException(failed);
        }
    }

    private static void record(String call) {
        synchronized (CALLS) {
            CALLS.add(call);
        }
    }

    private static String field(String json, String name) {
        var matcher = java.util.regex.Pattern.compile("\"" + name + "\":\"([^\"]*)\"").matcher(json);
        return matcher.find() ? matcher.group(1) : "";
    }

    private static String number(String json, String name) {
        var matcher = java.util.regex.Pattern.compile("\"" + name + "\":([0-9]+)").matcher(json);
        return matcher.find() ? matcher.group(1) : "";
    }
}
