package com.javaboard.shop;

import com.javaboard.domain.security.AdminRole;
import com.javaboard.shop.domain.ShopCategory;
import com.javaboard.shop.domain.ShopProductOption;
import com.javaboard.shop.repository.ShopCartItemRepository;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.repository.ShopProductOptionRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Product options (선택 옵션 and 추가 상품): saved on the admin edit page, picked on the product page (each with its
 * quantity), named and priced by their option in the cart and the order, and taking and giving back their own stock.
 * Usernames start with "shop-opt-".
 */
class ShopOptionWebTest extends ShopWebTest {

    private static final java.util.concurrent.atomic.AtomicInteger ADMINS = new java.util.concurrent.atomic.AtomicInteger();
    private String admin;
    private static final String ADMIN_PASSWORD = "Admin!pass12";

    @Autowired private ShopCategoryRepository categories;
    @Autowired private ShopProductRepository products;
    @Autowired private ShopProductOptionRepository options;
    @Autowired private ShopCartItemRepository cartItems;
    @Autowired private ShopOrderRepository orders;
    @Autowired private ShopOrderItemRepository orderItems;

    private Long category;

    @BeforeEach
    void admin() {
        admin = "shop-opt-admin" + ADMINS.incrementAndGet();
        members().admin(admin, ADMIN_PASSWORD, AdminRole.SUPER_ADMIN);
        category = categories.save(new ShopCategory("옵션 분류", 1)).getId();
    }

    @Test
    void theAdminMakesChoicesAndExtrasAndTheProductCountsTheirStock() throws Exception {
        var id = server("옵션 1U 서버");
        var view = options.findByProductIdOrderByExtraAscSortOrderAsc(id);
        assertThat(view).extracting(ShopProductOption::getLabel)
                .containsExactly("Xeon / 16GB", "Xeon / 32GB", "Xeon / 64GB", "레일 키트");
        // The product's stock is its choices' on sale: 5 + 8 (64GB is not on sale).
        assertThat(products.findById(id).orElseThrow().getStock()).isEqualTo(13);
        assertThat(page("/shop-admin/shop-products/" + id, admin, ADMIN_PASSWORD).body())
                .contains("value=\"CPU\"", "value=\"16GB, 32GB, 64GB\"", "Xeon / 32GB", "value=\"레일 키트\"");

        // A choice that is not a combination of the values, or values with "/", are refused.
        var wrong = sendJson("PUT", "/api/admin/shop/products/" + id, admin, ADMIN_PASSWORD, request("옵션 1U 서버",
                """
                {"groups":[{"name":"메모리","values":["16GB"]}],"choices":[{"label":"32GB","price":0,"stock":1}]}"""));
        assertThat(wrong.statusCode()).isEqualTo(400);
        assertThat(wrong.body()).contains("조합 만들기");
        assertThat(sendJson("PUT", "/api/admin/shop/products/" + id, admin, ADMIN_PASSWORD, request("옵션 1U 서버",
                """
                {"groups":[{"name":"메모리","values":["16/32GB"]}],"choices":[]}""")).statusCode()).isEqualTo(400);

        // The shopper sees the choices on sale (the sold out one marked) and the extras.
        members().member("shop-opt-viewer", MEMBER_PASSWORD, "옵션보기");
        var shown = page("/shop/items/" + id, "shop-opt-viewer", MEMBER_PASSWORD).body();
        assertThat(shown).contains("CPU / 메모리 *", "Xeon / 32GB (+120,000원)", "레일 키트 (+45,000원)", "/site-ui/shop/options")
                .doesNotContain("Xeon / 64GB");
        assertThat(appCall("GET", "/shop/api/v1/products/" + id, null, null).body())
                .contains("\"groups\":[{\"name\":\"CPU\",\"values\":[\"Xeon\"]},{\"name\":\"메모리\"", "\"label\":\"레일 키트\"")
                .doesNotContain("64GB\",\"price");
    }

    @Test
    void aMemberOrdersPicksAndTheirStockComesBackOnCancel() throws Exception {
        var user = "shop-opt-buyer";
        members().member(user, MEMBER_PASSWORD, "옵션구매");
        var id = server("옵션 주문 서버");
        var small = option(id, "Xeon / 16GB");
        var big = option(id, "Xeon / 32GB");
        var rail = option(id, "레일 키트");

        // A product with choices cannot be put in the cart without one.
        assertThat(post(user, "/shop/cart", Map.of("productId", id.toString())).statusCode()).isEqualTo(400);
        var added = post(user, "/shop/cart", Map.of("productId", id.toString(), "buy", "true"),
                List.of(small + ":2", big + ":1", rail + ":1"));
        assertThat(added.statusCode()).isEqualTo(302);
        assertThat(added.headers().firstValue("Location").orElseThrow()).contains("/shop/order?lines=").contains("&lines=");
        assertThat(page("/shop/cart", user, MEMBER_PASSWORD).body())
                .contains("옵션 주문 서버 (Xeon / 16GB)", "옵션 주문 서버 (Xeon / 32GB)", "레일 키트 (옵션 주문 서버 추가 상품)",
                        "2,000,000원", "1,120,000원", "45,000원");

        assertThat(post(user, "/shop/orders", orderFields(false)).statusCode()).isEqualTo(302);
        var order = orders.findByUserIdOrderByIdDesc(members().id(user)).getFirst();
        assertThat(order.getTotal()).isEqualTo(2_000_000 + 1_120_000 + 45_000);
        assertThat(orderItems.findByOrderIdOrderById(order.getId())).extracting(item -> item.label())
                .containsExactly("옵션 주문 서버 (Xeon / 16GB) × 2", "옵션 주문 서버 (Xeon / 32GB) × 1",
                        "레일 키트 (옵션 주문 서버 추가 상품) × 1");
        assertThat(stock(small)).isEqualTo(3);
        assertThat(stock(big)).isEqualTo(7);
        assertThat(stock(rail)).isEqualTo(19);
        assertThat(products.findById(id).orElseThrow().getStock()).isEqualTo(10);

        assertThat(post(user, "/shop/orders/" + order.getId() + "/cancel", Map.of()).statusCode()).isEqualTo(302);
        assertThat(stock(small)).isEqualTo(5);
        assertThat(stock(big)).isEqualTo(8);
        assertThat(stock(rail)).isEqualTo(20);
        assertThat(products.findById(id).orElseThrow().getStock()).isEqualTo(13);
    }

    @Test
    void theAppAndAVisitorsCartTakeOptionsAndARemovedOptionLeavesTheCarts() throws Exception {
        var user = "shop-opt-app";
        members().member(user, MEMBER_PASSWORD, "옵션앱");
        var id = server("옵션 앱 서버");
        var big = option(id, "Xeon / 32GB");
        var token = appToken(user, MEMBER_PASSWORD);
        assertThat(appCall("POST", "/api/v1/shop/cart", token, "{\"productId\":" + id + "}").statusCode()).isEqualTo(400);
        var added = appCall("POST", "/api/v1/shop/cart", token, "{\"productId\":" + id + ",\"optionId\":" + big + ",\"quantity\":2}");
        assertThat(added.statusCode()).isEqualTo(200);
        assertThat(added.body()).contains("옵션 앱 서버 (Xeon / 32GB)", "\"total\":2240000");

        var visitor = "shop-opt-visitor";
        members().member(visitor, MEMBER_PASSWORD, "옵션방문");
        var rail = option(id, "레일 키트");
        post(visitor, "/shop/cart/merge", Map.of("lines", """
                [{"productId":%d,"optionId":%d,"install":false,"quantity":1},{"productId":%d,"install":false,"quantity":1}]"""
                .formatted(id, rail, id)));
        assertThat(cartItems.findAll().stream().filter(item -> item.getUserId().equals(members().id(visitor))))
                .extracting(item -> item.getOptionId()).containsExactly(rail);

        // The admin takes 32GB and the rail kit away: they leave every cart.
        assertThat(sendJson("PUT", "/api/admin/shop/products/" + id, admin, ADMIN_PASSWORD, request("옵션 앱 서버",
                """
                {"groups":[{"name":"CPU","values":["Xeon"]},{"name":"메모리","values":["16GB"]}],
                 "choices":[{"id":%d,"label":"Xeon / 16GB","price":0,"stock":5,"onSale":true}],"extras":[]}"""
                        .formatted(option(id, "Xeon / 16GB")))).statusCode()).isEqualTo(200);
        assertThat(cartItems.countByUserId(members().id(user))).isZero();
        assertThat(cartItems.countByUserId(members().id(visitor))).isZero();
        assertThat(products.findById(id).orElseThrow().getStock()).isEqualTo(5);
    }

    /** A product with CPU × 메모리 choices (16GB 5개, 32GB +120,000원 8개, 64GB not on sale) and a rail kit extra. */
    private Long server(String name) throws Exception {
        var created = sendJson("POST", "/api/admin/shop/products", admin, ADMIN_PASSWORD, request(name, """
                {"groups":[{"name":"CPU","values":["Xeon"]},{"name":"메모리","values":["16GB","32GB","64GB"]}],
                 "choices":[{"label":"Xeon / 16GB","price":0,"stock":5,"onSale":true},
                            {"label":"Xeon / 32GB","price":120000,"stock":8,"onSale":true},
                            {"label":"Xeon / 64GB","price":300000,"stock":2,"onSale":false}],
                 "extras":[{"label":"레일 키트","price":45000,"stock":20,"onSale":true}]}"""));
        assertThat(created.statusCode()).as(created.body()).isEqualTo(201);
        return JsonPath.<Integer>read(created.body(), "$.id").longValue();
    }

    private String request(String name, String options) {
        return """
                {"categoryId":%d,"name":"%s","price":1000000,"shippingFee":0,"stock":99,"installAvailable":false,
                 "visible":true,"content":"설명","options":%s}""".formatted(category, name, options);
    }

    private Long option(Long productId, String label) {
        return options.findByProductIdOrderByExtraAscSortOrderAsc(productId).stream()
                .filter(option -> option.getLabel().equals(label)).findFirst().orElseThrow().getId();
    }

    private int stock(Long optionId) {
        return options.findById(optionId).orElseThrow().getStock();
    }

    /** A form post with repeated "pick" fields. */
    private java.net.http.HttpResponse<String> post(String user, String path, Map<String, String> fields, List<String> picks)
            throws Exception {
        var all = new java.util.LinkedHashMap<String, String>(fields);
        var body = new StringBuilder();
        for (var entry : all.entrySet()) {
            body.append(enc(entry.getKey())).append('=').append(enc(entry.getValue())).append('&');
        }
        for (var pick : picks) {
            body.append("pick=").append(enc(pick)).append('&');
        }
        var request = request(path, user, MEMBER_PASSWORD)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(body.toString()));
        return send(withCsrf(request, user, MEMBER_PASSWORD));
    }

    private static String enc(String value) {
        return java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8);
    }
}
