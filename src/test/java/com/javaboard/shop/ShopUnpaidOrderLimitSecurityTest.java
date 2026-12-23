package com.javaboard.shop;

import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.domain.ShopCategory;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import com.javaboard.support.InParallel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Security: one member cannot make the shop look sold out with orders they never pay. Usernames start with
 * "shop-unpaid-".
 */
class ShopUnpaidOrderLimitSecurityTest extends ShopWebTest {

    @Autowired private ShopCategoryRepository categories;
    @Autowired private ShopProductRepository products;
    @Autowired private ShopOrderRepository orders;

    private Long category;

    @BeforeEach
    void catalog() {
        category = categories.save(new ShopCategory("미입금 분류", 1)).getId();
    }

    @Test
    void aSixthUnpaidOrderIsRefusedUntilOneIsCanceled() throws Exception {
        var user = "shop-unpaid-many";
        members().member(user, MEMBER_PASSWORD, "미입금많이");
        for (int i = 0; i < 5; i++) {
            assertThat(order(user, product(10), 1)).isEmpty();
        }
        var next = product(10);
        assertThat(order(user, next, 1)).contains("결제를 기다리는 주문이 5개 있습니다");
        assertThat(products.findById(next.getId()).orElseThrow().getStock()).isEqualTo(10);
        var first = orders.findByUserIdOrderByIdDesc(members().id(user)).getLast();
        post(user, "/shop/orders/" + first.getId() + "/cancel", Map.of());
        assertThat(orders.findById(first.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELED);
        assertThat(post(user, "/shop/orders", orderFields(false)).statusCode()).isEqualTo(302);
    }

    @Test
    void unpaidOrdersTogetherHoldNoMoreOfAProductThanOneCartLine() throws Exception {
        var user = "shop-unpaid-hold";
        members().member(user, MEMBER_PASSWORD, "재고묶기");
        var product = product(500);
        assertThat(order(user, product, 90)).isEmpty();
        assertThat(order(user, product, 10)).contains("합쳐 99개까지 주문할 수 있습니다");
        assertThat(products.findById(product.getId()).orElseThrow().getStock()).isEqualTo(410);
    }

    @Test
    void ordersSentAtOnceAreCountedOneByOne() throws Exception {
        var user = "shop-unpaid-rush";
        members().member(user, MEMBER_PASSWORD, "한꺼번에");
        for (int i = 0; i < 3; i++) {
            assertThat(order(user, product(10), 1)).isEmpty();
        }
        var token = appToken(user, MEMBER_PASSWORD);
        var lines = new ArrayList<Long>();
        for (int i = 0; i < 6; i++) {
            var product = product(10);
            post(user, "/shop/cart", Map.of("productId", product.getId().toString(), "quantity", "1"));
            lines.add(jdbcTemplate.queryForObject("SELECT id FROM shop_cart_items WHERE user_id = ? AND product_id = ?",
                    Long.class, members().id(user), product.getId()));
        }
        var statuses = InParallel.run(6, n -> appCall("POST", "/api/v1/shop/orders", token, """
                {"name":"받는 분","phone":"010-0000-0000","postcode":"06000","address1":"서울시 시험로 1","keepAddress":false,
                 "depositorName":"입금자","agree":true,"lines":[%d]}""".formatted(lines.get(n))).statusCode());
        assertThat(statuses).containsOnly(201, 409);
        assertThat(statuses.stream().filter(status -> status == 201)).hasSize(2);
        assertThat(orders.findByUserIdOrderByIdDesc(members().id(user))).hasSize(5);
    }

    private ShopProduct product(int stock) {
        return products.save(new ShopProduct(category, "미입금 상품", "설명", 1_000, 0, stock));
    }

    /** Orders the product; empty when it was placed, else the page that says why not. */
    private String order(String user, ShopProduct product, int quantity) throws Exception {
        post(user, "/shop/cart", Map.of("productId", product.getId().toString(), "quantity", String.valueOf(quantity)));
        var answer = post(user, "/shop/orders", orderFields(false));
        return answer.statusCode() == 302 ? "" : answer.body();
    }
}
