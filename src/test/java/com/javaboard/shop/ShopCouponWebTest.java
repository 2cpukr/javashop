package com.javaboard.shop;

import com.javaboard.domain.security.AdminRole;
import com.javaboard.service.member.MemberRegisteredEvent;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.domain.ShopCategory;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopMemberCouponRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import com.javaboard.shop.service.ShopMemberDataCleaner;
import com.javaboard.shop.service.ShopSettings;
import com.javaboard.shop.service.ShopSignupCoupon;
import com.javaboard.support.InParallel;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Coupons from the admin screen to the order: issued and zone coupons, the sign-up coupon, free shipping and a region's
 * extra fee, on the web and in the app. Usernames start with "shop-coupon-".
 */
class ShopCouponWebTest extends ShopWebTest {

    private static final String ADMIN_PASSWORD = "Admin!pass12";

    @Autowired private ShopCategoryRepository categories;
    @Autowired private ShopProductRepository products;
    @Autowired private ShopOrderRepository orders;
    @Autowired private ShopMemberCouponRepository memberCoupons;
    @Autowired private ShopSettings settings;
    @Autowired private ShopSignupCoupon signupCoupon;
    @Autowired private ShopMemberDataCleaner cleaner;
    @Autowired private TransactionTemplate transaction;

    private ShopProduct disk;

    @BeforeEach
    void catalog() {
        var category = categories.save(new ShopCategory("쿠폰 분류", 1));
        disk = products.save(new ShopProduct(category.getId(), "쿠폰용 디스크", "설명", 100_000, 3_000, 50));
    }

    @AfterEach
    void shopSettingsBack() {
        settings.set(ShopSettings.FREE_SHIPPING_OVER, "");
        settings.set(ShopSettings.SIGNUP_COUPON, "false");
    }

    @Test
    void aZoneCouponIsTakenOnceUsedOnAnOrderAndGivenBackWhenItIsCanceled() throws Exception {
        var admin = admin("shop-coupon-admin1");
        var refused = sendJson("POST", "/api/admin/shop/coupons", admin, ADMIN_PASSWORD, """
                {"source":"ZONE","name":"배송비 비율","kind":"SHIPPING","rate":true,"amount":50,"roundUnit":1,
                 "startsOn":"%s","endsOn":"%s","validDays":7}""".formatted(today(), today().plusDays(10)));
        assertThat(refused.statusCode()).isEqualTo(400);
        var created = sendJson("POST", "/api/admin/shop/coupons", admin, ADMIN_PASSWORD, """
                {"source":"ZONE","name":"새해 주문 10%%","kind":"ORDER","rate":true,"amount":10,"maxDiscount":5000,
                 "roundUnit":100,"minOrder":50000,"startsOn":"%s","endsOn":"%s","validDays":7}"""
                .formatted(today().minusDays(1), today().plusDays(10)));
        assertThat(created.statusCode()).as(created.body()).isEqualTo(201);
        long couponId = JsonPath.<Integer>read(created.body(), "$.id");
        assertThat(page("/shop-admin/shop-coupons?tab=zone", admin, ADMIN_PASSWORD).body())
                .contains("새해 주문 10%", "올려 둠");

        var visitor = send(htmlRequest("/shop/coupons"));
        assertThat(visitor.statusCode()).isEqualTo(200);
        assertThat(visitor.body()).contains("새해 주문 10%", "50,000원 이상 주문 · 최대 5,000원", "로그인하고 받기");

        var user = "shop-coupon-taker";
        members().member(user, MEMBER_PASSWORD, "쿠폰받는이");
        assertThat(post(user, "/shop/coupons/" + couponId + "/take", Map.of()).statusCode()).isEqualTo(302);
        assertThat(page("/shop/coupons", user, MEMBER_PASSWORD).body()).contains("받았어요");
        var again = post(user, "/shop/coupons/" + couponId + "/take", Map.of());
        assertThat(location(again)).doesNotContain("taken");
        assertThat(page("/shop/my-coupons", user, MEMBER_PASSWORD).body()).contains("새해 주문 10%", "쓸 수 있는 쿠폰 1");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM member_audit_logs WHERE action = 'SHOP_COUPON_TAKE'",
                Integer.class)).isPositive();

        post(user, "/shop/cart", Map.of("productId", disk.getId().toString(), "quantity", "1"));
        assertThat(page("/shop/order", user, MEMBER_PASSWORD).body()).contains("쿠폰", "새해 주문 10%");
        var fields = orderFields(false);
        fields.put("orderCoupon", String.valueOf(couponId));
        assertThat(post(user, "/shop/orders", fields).statusCode()).isEqualTo(302);
        var order = orders.findByUserIdOrderByIdDesc(members().id(user)).getFirst();
        assertThat(order.getDiscountTotal()).isEqualTo(5_000);
        assertThat(order.getTotal()).isEqualTo(100_000 + 3_000 - 5_000);
        assertThat(page("/shop/orders/" + order.getId(), user, MEMBER_PASSWORD).body()).contains("쿠폰 할인", "-5,000원");
        assertThat(page("/shop/my-coupons?past", user, MEMBER_PASSWORD).body()).contains("사용함 · 5,000원 할인");

        post(user, "/shop/orders/" + order.getId() + "/cancel", Map.of());
        assertThat(orders.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELED);
        assertThat(page("/shop/my-coupons", user, MEMBER_PASSWORD).body()).contains("쓸 수 있는 쿠폰 1");
    }

    @Test
    void aCouponIssuedToOneMemberIsTheirsAloneAndGoesWithTheirData() throws Exception {
        var admin = admin("shop-coupon-admin2");
        var owner = "shop-coupon-owner";
        members().member(owner, MEMBER_PASSWORD, "쿠폰주인");
        members().member("shop-coupon-else", MEMBER_PASSWORD, "다른회원");
        assertThat(sendJson("POST", "/api/admin/shop/coupons", admin, ADMIN_PASSWORD, issued("없는회원")).statusCode())
                .isEqualTo(400);
        assertThat(sendJson("POST", "/api/admin/shop/coupons", admin, ADMIN_PASSWORD, issued(owner)).statusCode())
                .isEqualTo(201);
        assertThat(page("/shop/my-coupons", owner, MEMBER_PASSWORD).body()).contains("디스크 2,000원");
        assertThat(page("/shop/my-coupons", "shop-coupon-else", MEMBER_PASSWORD).body()).doesNotContain("디스크 2,000원");

        var userId = members().id(owner);
        post(owner, "/shop/cart", Map.of("productId", disk.getId().toString(), "quantity", "1"));
        var fields = orderFields(false);
        var couponId = jdbcTemplate.queryForObject("SELECT id FROM shop_coupons WHERE user_id = ?", Long.class, userId);
        fields.put("orderCoupon", String.valueOf(couponId));
        post(owner, "/shop/orders", fields);
        assertThat(memberCoupons.findByUserIdOrderByIdDesc(userId)).hasSize(1);

        transaction.executeWithoutResult(status -> cleaner.clean(userId));
        assertThat(memberCoupons.findByUserIdOrderByIdDesc(userId)).isEmpty();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM shop_coupons WHERE user_id = ?", Integer.class, userId))
                .isZero();
    }

    @Test
    void aNewMemberGetsTheSignUpCouponAndFreeShippingAndTheRegionFeeShowOnTheOrder() throws Exception {
        var admin = admin("shop-coupon-admin3");
        assertThat(sendJson("PUT", "/api/admin/shop/settings", admin, ADMIN_PASSWORD, """
                {"name":"쇼핑몰","bankAccount":"","depositDays":3,"freeShippingOver":100000,"signupCoupon":true,
                 "signupAmount":3000,"signupMinOrder":30000,"signupDays":30}""").statusCode()).isEqualTo(204);
        assertThat(sendJson("POST", "/api/admin/shop/shipping-regions", admin, ADMIN_PASSWORD,
                "{\"name\":\"쿠폰 섬\",\"zipFrom\":\"63000\",\"zipTo\":\"63644\",\"fee\":3000}").statusCode()).isEqualTo(201);
        assertThat(sendJson("POST", "/api/admin/shop/shipping-regions", admin, ADMIN_PASSWORD,
                "{\"name\":\"거꾸로\",\"zipFrom\":\"63644\",\"zipTo\":\"63000\",\"fee\":3000}").statusCode()).isEqualTo(400);
        assertThat(page("/shop-admin/shop-settings", admin, ADMIN_PASSWORD).body()).contains("쿠폰 섬", "63000");

        var user = "shop-coupon-newbie";
        members().member(user, MEMBER_PASSWORD, "새회원");
        var userId = members().id(user);
        signupCoupon.onRegistered(new MemberRegisteredEvent(userId));
        assertThat(page("/shop/my-coupons", user, MEMBER_PASSWORD).body()).contains("회원가입 축하 쿠폰", "30,000원 이상 주문");

        post(user, "/shop/cart", Map.of("productId", disk.getId().toString(), "quantity", "1"));
        assertThat(page("/shop/cart", user, MEMBER_PASSWORD).body()).contains("무료 배송으로 보내 드려요");
        var preview = post(user, "/shop/order/price", Map.of("postcode", "63100"));
        assertThat(preview.body()).contains("\"shipping\":0", "\"freeShipping\":true", "\"extraShipping\":3000",
                "\"extraRegion\":\"쿠폰 섬\"", "\"total\":103000");

        var fields = orderFields(false);
        fields.put("postcode", "63100");
        post(user, "/shop/orders", fields);
        var order = orders.findByUserIdOrderByIdDesc(userId).getFirst();
        assertThat(order.getExtraShipping()).isEqualTo(3_000);
        assertThat(order.getExtraShippingRegion()).isEqualTo("쿠폰 섬");
        assertThat(order.getTotal()).isEqualTo(103_000);
        assertThat(page("/shop/orders/" + order.getId(), user, MEMBER_PASSWORD).body()).contains("추가 배송비 (쿠폰 섬)");
    }

    @Test
    void theAppTakesZoneCouponsAndPricesTheOrderWithThem() throws Exception {
        var admin = admin("shop-coupon-admin4");
        var created = sendJson("POST", "/api/admin/shop/coupons", admin, ADMIN_PASSWORD, """
                {"source":"ZONE","name":"앱 배송비","kind":"SHIPPING","rate":false,"amount":3000,
                 "startsOn":"%s","endsOn":"%s","validDays":3}""".formatted(today(), today().plusDays(5)));
        long couponId = JsonPath.<Integer>read(created.body(), "$.id");
        var user = "shop-coupon-app";
        members().member(user, MEMBER_PASSWORD, "앱쿠폰");
        var token = appToken(user, MEMBER_PASSWORD);
        assertThat(appCall("GET", "/api/v1/shop/coupon-zone", token, null).body()).contains("앱 배송비", "\"taken\":false");
        assertThat(appCall("POST", "/api/v1/shop/coupon-zone/" + couponId + "/take", token, "").body()).contains("앱 배송비");
        assertThat(appCall("POST", "/api/v1/shop/coupon-zone/" + couponId + "/take", token, "").statusCode()).isEqualTo(409);

        appCall("POST", "/api/v1/shop/cart", token, "{\"productId\":" + disk.getId() + ",\"quantity\":1}");
        assertThat(appCall("GET", "/api/v1/shop/order-coupons", token, null).body()).contains("앱 배송비");
        var priced = appCall("POST", "/api/v1/shop/order-price", token,
                "{\"postcode\":\"06000\",\"coupons\":{\"shipping\":" + couponId + "}}");
        assertThat(priced.body()).contains("\"discount\":3000", "\"total\":100000", "\"error\":null");
        var wrong = appCall("POST", "/api/v1/shop/order-price", token,
                "{\"postcode\":\"06000\",\"coupons\":{\"order\":" + couponId + "}}");
        assertThat(wrong.body()).contains("\"discount\":0", "주문 금액 할인 쿠폰이 아닙니다");
        assertThat(appCall("GET", "/api/v1/shop/coupons", null, null).statusCode()).isEqualTo(401);
    }

    @Test
    void ordersSentAtTheSameMomentCannotShareOneCoupon() throws Exception {
        var admin = admin("shop-coupon-admin-race");
        var user = "shop-coupon-race";
        members().member(user, MEMBER_PASSWORD, "동시쿠폰");
        var userId = members().id(user);
        var token = appToken(user, MEMBER_PASSWORD);
        // One taken from the zone (the member has its row), one issued to everyone (its row is made when used).
        for (var source : List.of("ZONE", "ISSUE")) {
            var created = sendJson("POST", "/api/admin/shop/coupons", admin, ADMIN_PASSWORD, """
                    {"source":"%s","name":"동시 쿠폰","kind":"ORDER","rate":false,"amount":50000,"roundUnit":1,
                     "startsOn":"%s","endsOn":"%s","validDays":7}""".formatted(source, today(), today().plusDays(10)));
            assertThat(created.statusCode()).as(created.body()).isEqualTo(201);
            long couponId = JsonPath.<Integer>read(created.body(), "$.id");
            post(user, "/shop/coupons/" + couponId + "/take", Map.of());
            for (int i = 0; i < 6; i++) {
                var product = products.save(new ShopProduct(disk.getCategoryId(), "동시 상품 " + i, "설명", 100_000, 0, 50));
                post(user, "/shop/cart", Map.of("productId", product.getId().toString(), "quantity", "1"));
            }
            var lines = jdbcTemplate.queryForList("SELECT id FROM shop_cart_items WHERE user_id = ? ORDER BY id", Long.class, userId);
            var statuses = InParallel.run(6, n -> appCall("POST", "/api/v1/shop/orders", token, """
                    {"name":"받는 분","phone":"010-0000-0000","postcode":"06000","address1":"서울시 시험로 1","keepAddress":false,
                     "depositorName":"입금자","agree":true,"lines":[%d],"coupons":{"lines":{},"order":%d}}"""
                    .formatted(lines.get(n), couponId)).statusCode());
            assertThat(statuses).as(source).containsOnlyOnce(201).allMatch(status -> status == 201 || status == 400 || status == 409);
            assertThat(orders.findByUserIdOrderByIdDesc(userId).getFirst().getDiscountTotal()).isEqualTo(50_000);
            assertThat(orders.findByUserIdOrderByIdDesc(userId)).hasSize(source.equals("ZONE") ? 1 : 2);
            jdbcTemplate.update("DELETE FROM shop_cart_items WHERE user_id = ?", userId);
            // Issued to everyone: gone again for the other tests' members.
            assertThat(sendJson("DELETE", "/api/admin/shop/coupons/" + couponId, admin, ADMIN_PASSWORD, "").statusCode())
                    .isBetween(200, 204);
        }
    }

    private String admin(String username) {
        members().admin(username, ADMIN_PASSWORD, AdminRole.SUPER_ADMIN);
        return username;
    }

    private String issued(String username) {
        return """
                {"source":"ISSUE","name":"디스크 2,000원","kind":"ORDER","rate":false,"amount":2000,"username":"%s",
                 "startsOn":"%s","endsOn":"%s"}""".formatted(username, today().minusDays(1), today().plusDays(30));
    }

    private static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Seoul"));
    }
}
