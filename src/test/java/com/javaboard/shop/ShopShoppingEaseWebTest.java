package com.javaboard.shop;

import com.javaboard.domain.security.AdminRole;
import com.javaboard.shop.domain.CashReceipt;
import com.javaboard.shop.domain.ShopCategory;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.repository.ShopCartItemRepository;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import com.javaboard.shop.service.ShopCart;
import com.javaboard.shop.service.ShopFooter;
import com.javaboard.shop.service.ShopSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;

import java.util.LinkedHashMap;
import java.util.Map;

import static com.javaboard.support.TextOrder.inOrder;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Easier shopping: the list's sorting, ordering chosen cart lines or one product (바로 구매), a visitor's cart moved
 * into the member's, the postcode search's page policy, the deposit notice, 현금영수증 and the shop's footer.
 * Usernames start with "shop-ease-".
 */
class ShopShoppingEaseWebTest extends ShopWebTest {

    private static final String ADMIN_PASSWORD = "Admin!pass12";

    @Autowired private ShopCategoryRepository categories;
    @Autowired private ShopProductRepository products;
    @Autowired private ShopCartItemRepository cartItems;
    @Autowired private ShopOrderRepository orders;
    @Autowired private ShopOrderItemRepository orderItems;
    @Autowired private ShopCart cart;
    @Autowired private ShopSettings settings;
    @Autowired private ShopFooter footer;

    private ShopCategory category;
    private ShopProduct cheap;
    private ShopProduct dear;

    @BeforeEach
    void catalog() {
        category = categories.save(new ShopCategory("편한 분류", 1));
        dear = new ShopProduct(category.getId(), "가나 편한 서버", "설명", 900_000, 0, 10);
        dear.offerInstallation(50_000L);
        dear = products.save(dear);
        cheap = products.save(new ShopProduct(category.getId(), "다라 편한 램", "설명", 40_000, 3_000, 10));
        settings.set(ShopSettings.BANK_ACCOUNT, "편한은행 111-222 (예금주 시험)");
    }

    @AfterEach
    void plainFooter() {
        jdbcTemplate.update("DELETE FROM shop_settings WHERE setting_key LIKE 'shop.footer.%'");
    }

    @Test
    void theListSortsByNewestPriceAndName() throws Exception {
        var path = "/shop?category=" + category.getId();
        assertThat(send(request(path)).body()).satisfies(inOrder("다라 편한 램", "가나 편한 서버"));
        assertThat(send(request(path + "&sort=price_desc")).body()).satisfies(inOrder("가나 편한 서버", "다라 편한 램"))
                .contains("class=\"on\">높은 가격");
        assertThat(send(request(path + "&sort=price")).body()).satisfies(inOrder("다라 편한 램", "가나 편한 서버"));
        assertThat(send(request(path + "&sort=name")).body()).satisfies(inOrder("가나 편한 서버", "다라 편한 램"));
        assertThat(send(request("/shop/api/v1/products?sort=price_desc&category=" + category.getId())).body())
                .satisfies(inOrder("가나 편한 서버", "다라 편한 램"));
    }

    @Test
    void aMemberOrdersTheChosenLinesAndTheRestStaysInTheCart() throws Exception {
        var user = member("shop-ease-chooser");
        var userId = members().id(user);
        var server = cart.add(userId, dear.getId(), null, true, 1);
        var ram = cart.add(userId, cheap.getId(), null, false, 2);

        assertThat(page("/shop/cart", user, MEMBER_PASSWORD).body()).contains("모두 주문", "고른 상품 주문 (2)", "모두 고르기");
        var form = page("/shop/order?lines=" + ram, user, MEMBER_PASSWORD);
        assertThat(form.body()).contains("다라 편한 램").doesNotContain("가나 편한 서버");
        assertThat(form.headers().firstValue("Content-Security-Policy").orElseThrow())
                .contains("https://t1.kakaocdn.net", "https://postcode.map.kakao.com");
        assertThat(page("/shop/cart", user, MEMBER_PASSWORD).headers().firstValue("Content-Security-Policy").orElse(""))
                .doesNotContain("kakaocdn");

        var fields = new LinkedHashMap<>(orderFields(false));
        fields.put("lines", ram.toString());
        assertThat(post(user, "/shop/orders", fields).statusCode()).isEqualTo(302);
        var order = orders.findByUserIdOrderByIdDesc(userId).getFirst();
        assertThat(orderItems.findByOrderIdOrderById(order.getId())).singleElement()
                .satisfies(item -> assertThat(item.getProductId()).isEqualTo(cheap.getId()));
        assertThat(order.getTotal()).isEqualTo(83_000);
        assertThat(cartItems.findAllById(java.util.List.of(server, ram))).singleElement()
                .satisfies(line -> assertThat(line.getId()).isEqualTo(server));

        var token = appToken(user, MEMBER_PASSWORD);
        assertThat(appCall("POST", "/api/v1/shop/order-price", token,
                "{\"postcode\":\"06000\",\"lines\":[" + server + "]}").body()).contains("\"goods\":900000");
    }

    @Test
    void buyNowOrdersOnlyThatProduct() throws Exception {
        var user = member("shop-ease-buyer");
        var userId = members().id(user);
        cart.add(userId, cheap.getId(), null, false, 1);
        var buy = post(user, "/shop/cart", Map.of("productId", dear.getId().toString(), "quantity", "2", "buy", "true"));
        var location = buy.headers().firstValue(HttpHeaders.LOCATION).orElseThrow();
        assertThat(location).contains("/shop/order?lines=");
        var line = Long.valueOf(location.substring(location.indexOf("lines=") + 6));
        assertThat(cartItems.findById(line).orElseThrow().getQuantity()).isEqualTo(2);
        assertThat(page(location.replaceFirst("^https?://[^/]+", ""), user, MEMBER_PASSWORD).body())
                .contains("가나 편한 서버").doesNotContain("다라 편한 램");
    }

    @Test
    void aVisitorsCartMovesIntoTheMembersCartAfterSigningIn() throws Exception {
        var visitor = send(request("/shop/guest-cart"));
        assertThat(visitor.statusCode()).isEqualTo(200);
        assertThat(visitor.body()).contains("로그인하고 주문하기", "guest-lines");
        assertThat(send(request("/shop/items/" + cheap.getId())).body()).contains("id=\"shop-add\"", "data-guest=\"/shop/guest-cart\"");

        var user = member("shop-ease-guest");
        var userId = members().id(user);
        assertThat(page("/shop/guest-cart", user, MEMBER_PASSWORD).statusCode()).isEqualTo(302);
        cart.add(userId, cheap.getId(), null, false, 1);
        var hidden = products.save(new ShopProduct(category.getId(), "숨긴 편한 상품", "설명", 1_000, 0, 10));
        hidden.setVisible(false);
        products.save(hidden);

        var lines = "[{\"productId\":" + cheap.getId() + ",\"install\":false,\"quantity\":3},"
                + "{\"productId\":" + dear.getId() + ",\"install\":true,\"quantity\":1},"
                + "{\"productId\":" + hidden.getId() + ",\"install\":false,\"quantity\":1},"
                + "{\"productId\":" + cheap.getId() + ",\"install\":true,\"quantity\":1}]";
        assertThat(post(user, "/shop/cart/merge", Map.of("lines", lines)).statusCode()).isEqualTo(302);
        var merged = cart.lines(userId, java.util.List.of());
        assertThat(merged).extracting(line -> line.name() + "/" + line.install() + "/" + line.quantity())
                .containsExactlyInAnyOrder("다라 편한 램/false/4", "가나 편한 서버/true/1");
        assertThat(post(user, "/shop/cart/merge", Map.of("lines", "not json")).statusCode()).isEqualTo(302);
    }

    @Test
    void aWaitingDepositShowsOnEveryShopPage() throws Exception {
        var user = member("shop-ease-deposit");
        cart.add(members().id(user), cheap.getId(), null, false, 1);
        assertThat(page("/shop", user, MEMBER_PASSWORD).body()).doesNotContain("입금을 기다리는 주문");
        post(user, "/shop/orders", orderFields(false));
        assertThat(page("/shop", user, MEMBER_PASSWORD).body())
                .contains("입금을 기다리는 주문이 1건 있어요.", "43,000원", "편한은행 111-222", "주문 보기");
        assertThat(page("/shop/orders", user, MEMBER_PASSWORD).body()).contains("입금 기한", "편한은행 111-222");
        assertThat(send(request("/shop")).body()).doesNotContain("입금을 기다리는 주문");
    }

    @Test
    void aCashReceiptIsAskedWithTheOrderAndMarkedIssuedAfterTheDeposit() throws Exception {
        var user = member("shop-ease-receipt");
        var userId = members().id(user);
        cart.add(userId, cheap.getId(), null, false, 1);
        var fields = new LinkedHashMap<>(orderFields(false));
        fields.put("cashReceipt", "BUSINESS");
        fields.put("cashReceiptNumber", "010-1234-5678");
        assertThat(post(user, "/shop/orders", fields).body()).contains("현금영수증 사업자등록번호를 숫자로 입력해 주세요.");
        fields.put("cashReceipt", "PERSONAL");
        assertThat(post(user, "/shop/orders", fields).statusCode()).isEqualTo(302);
        var order = orders.findByUserIdOrderByIdDesc(userId).getFirst();
        assertThat(order.getCashReceipt()).isEqualTo(CashReceipt.PERSONAL);
        assertThat(order.getCashReceiptNumber()).isEqualTo("010-1234-5678");

        var admin = admin("shop-ease-admin");
        var issue = "/api/admin/shop/orders/" + order.getId() + "/cash-receipt";
        assertThat(sendJson("POST", issue, admin, ADMIN_PASSWORD, "").statusCode()).isEqualTo(409);
        assertThat(sendJson("PUT", "/api/admin/shop/orders/" + order.getId() + "/status", admin, ADMIN_PASSWORD,
                "{\"status\":\"PAID\"}").statusCode()).isEqualTo(204);
        assertThat(page("/shop-admin/shop-orders?status=RECEIPT", admin, ADMIN_PASSWORD).body())
                .contains("현금영수증 발행 전", "다라 편한 램");
        assertThat(sendJson("POST", "/api/admin/shop/orders/" + order.getId() + "/info", admin, ADMIN_PASSWORD, "").body())
                .contains("\"cashReceipt\":\"개인 소득공제\"", "\"cashReceiptIssuedAt\":null");
        assertThat(sendJson("POST", issue, admin, ADMIN_PASSWORD, "").statusCode()).isEqualTo(204);
        assertThat(sendJson("POST", issue, admin, ADMIN_PASSWORD, "").statusCode()).isEqualTo(409);
        assertThat(page("/shop-admin/shop-orders?status=RECEIPT", admin, ADMIN_PASSWORD).body()).contains("주문이 없습니다.");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM admin_audit_logs WHERE action = 'SHOP_CASH_RECEIPT_ISSUED'"
                + " AND target_id = ?", Long.class, order.getId().toString())).isEqualTo(1);

        assertThat(page("/shop/orders/" + order.getId(), user, MEMBER_PASSWORD).body()).contains("현금영수증: 개인 소득공제 · 발행함");
        assertThat(appCall("GET", "/api/v1/shop/orders/" + order.getId(), appToken(user, MEMBER_PASSWORD), null).body())
                .contains("\"cashReceipt\":\"PERSONAL\"", "\"cashReceiptIssued\":true");
    }

    @Test
    void theShopFooterIsWrittenInTheShopSettings() throws Exception {
        var admin = admin("shop-ease-footer");
        var path = "/api/admin/shop/settings/footer";
        assertThat(sendJson("PUT", path, admin, ADMIN_PASSWORD,
                "{\"top\":\"\",\"links\":\"약관 | javascript:alert(1)\",\"text\":\"\"}").statusCode()).isEqualTo(400);
        assertThat(sendJson("PUT", path, admin, ADMIN_PASSWORD,
                "{\"top\":\"\",\"links\":\"약관 | //example.com\",\"text\":\"\"}").statusCode()).isEqualTo(400);
        assertThat(sendJson("PUT", path, admin, ADMIN_PASSWORD, """
                {"top":"고객센터 02-000-0000 | tel:020000000\\n평일 10~18시",
                 "links":"이용약관 | /shop/terms\\n**개인정보처리방침** | /shop/privacy\\n\\n\\n반품 안내 | https://example.com/r",
                 "text":"상호 편한상점 · 대표 시험\\n사업자 정보 확인 | https://www.ftc.go.kr/\\n<b>굵게</b>"}
                """).statusCode()).isEqualTo(204);
        assertThat(footer.current().links()).isEqualTo("이용약관 | /shop/terms\n**개인정보처리방침** | /shop/privacy\n\n반품 안내 | https://example.com/r");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM admin_audit_logs WHERE action = 'SHOP_SETTINGS_UPDATE'"
                + " AND target_id LIKE 'shop.footer.%'", Long.class)).isGreaterThanOrEqualTo(3);
        assertThat(page("/shop-admin/shop-settings", admin, ADMIN_PASSWORD).body()).contains("바닥글", "편한상점");

        var shop = send(request("/shop")).body();
        assertThat(shop).contains("href=\"tel:020000000\"", "평일 10~18시", "href=\"/shop/terms\"",
                        "class=\"bold\">개인정보처리방침", "href=\"https://www.ftc.go.kr/\"", "&lt;b&gt;굵게&lt;/b&gt;")
                .satisfies(inOrder("이용약관", "개인정보처리방침", "반품 안내", "커뮤니티로 가기", "상호 편한상점"));
    }

    private String member(String username) {
        members().member(username, MEMBER_PASSWORD, username.replace("shop-ease-", "편한"));
        return username;
    }

    private String admin(String username) {
        members().admin(username, ADMIN_PASSWORD, AdminRole.SUPER_ADMIN);
        return username;
    }
}
