package com.javaboard.shop;

import com.javaboard.domain.security.AdminRole;
import com.javaboard.shop.domain.ShopCategory;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.dto.OrderRequest;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import com.javaboard.shop.repository.ShopQuestionRepository;
import com.javaboard.shop.repository.ShopReviewRepository;
import com.javaboard.shop.service.ShopCart;
import com.javaboard.shop.service.ShopOrders;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Product reviews (only of received products, once per line, the nickname partly hidden, the shop's reply and
 * hiding) and questions (secret ones read only by the asker, the shop's answer, at most five waiting). Usernames start
 * with "shop-fb-".
 */
class ShopFeedbackWebTest extends ShopWebTest {

    private static final String ADMIN_PASSWORD = "Admin!pass12";

    @Autowired private ShopCategoryRepository categories;
    @Autowired private ShopProductRepository products;
    @Autowired private ShopOrderItemRepository orderItems;
    @Autowired private ShopReviewRepository reviews;
    @Autowired private ShopQuestionRepository questions;
    @Autowired private ShopCart cart;
    @Autowired private ShopOrders shopOrders;

    @Test
    void aMemberReviewsAReceivedProductOnceAndTheShopRepliesOrHidesIt() throws Exception {
        var user = "shop-fb-buyer";
        var admin = "shop-fb-admin";
        members().member(user, MEMBER_PASSWORD, "후기남김이");
        members().admin(admin, ADMIN_PASSWORD, AdminRole.SUPER_ADMIN);
        var product = product("후기 서버");
        var orderId = order(user, product);
        var itemId = orderItems.findByOrderIdOrderById(orderId).getFirst().getId();
        var path = "/shop/orders/" + orderId + "/items/" + itemId + "/review";

        // Not received yet: nothing to review, and a review is refused.
        assertThat(page("/shop/orders/" + orderId, user, MEMBER_PASSWORD).body()).doesNotContain("후기 쓰기");
        assertThat(location(post(user, path, Map.of("rating", "5", "content", "좋아요")))).contains("review=" + itemId);
        assertThat(reviews.count()).isZero();

        jdbcTemplate.update("update shop_orders set status = 'DONE' where id = ?", orderId);
        assertThat(page("/shop/orders/" + orderId + "?review=" + itemId, user, MEMBER_PASSWORD).body())
                .contains("후기 서버 후기 쓰기", "후기 쓰기 · 후기 서버", "후기 올리기");
        assertThat(location(post(user, path, Map.of("rating", "6", "content", "별이 많아요")))).contains("review=" + itemId);
        assertThat(location(post(user, path, Map.of("rating", "4", "content", "조용하고 빨라요")))).endsWith("#reviews");
        assertThat(location(post(user, path, Map.of("rating", "5", "content", "고쳐 씀: 아주 좋아요")))).endsWith("#reviews");
        assertThat(reviews.count()).isEqualTo(1);
        var review = reviews.findAll().getFirst();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM member_audit_logs WHERE action = 'SHOP_REVIEW_WRITE'",
                Long.class)).isEqualTo(2);

        var shown = page("/shop/items/" + product + "?tab=reviews", null, null).body();
        assertThat(shown).contains("후***이", "고쳐 씀: 아주 좋아요", "5.0", "후기 1").doesNotContain("후기남김이");
        assertThat(page("/shop/items/" + product, null, null).body()).contains(">★★★★★</span>", "5.0 (1)");
        assertThat(send(request("/shop/api/v1/products/" + product + "/reviews")).body())
                .contains("\"count\":1", "\"rating\":5", "\"name\":\"후***이\"");
        assertThat(send(request("/shop/api/v1/products?q=" + java.net.URLEncoder.encode("후기 서버", java.nio.charset.StandardCharsets.UTF_8))).body())
                .contains("\"reviews\":{\"" + product + "\":{\"count\":1,\"average\":5.0}}");

        assertThat(page("/shop-admin/shop-reviews?tab=reviews", admin, ADMIN_PASSWORD).body())
                .contains("상품 후기·문의", "후기남김이(shop-fb-buyer)", "고쳐 씀: 아주 좋아요");
        assertThat(sendJson("PUT", "/api/admin/shop/reviews/" + review.getId() + "/reply", admin, ADMIN_PASSWORD,
                "{\"text\":\"고맙습니다\"}").statusCode()).isEqualTo(204);
        assertThat(page("/shop/items/" + product + "?tab=reviews", null, null).body()).contains("쇼핑몰 답변", "고맙습니다");
        assertThat(sendJson("PUT", "/api/admin/shop/reviews/" + review.getId() + "/hidden", admin, ADMIN_PASSWORD,
                "{\"hidden\":true}").statusCode()).isEqualTo(204);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM admin_audit_logs WHERE action = 'SHOP_REVIEW_HIDE'",
                Long.class)).isEqualTo(1);
        assertThat(page("/shop/items/" + product + "?tab=reviews", null, null).body())
                .contains("아직 후기가 없어요").doesNotContain("고쳐 씀");
        assertThat(page("/shop-admin/shop-reviews?tab=hidden", admin, ADMIN_PASSWORD).body()).contains("고쳐 씀: 아주 좋아요");

        assertThat(location(post(user, "/shop/orders/" + orderId + "/reviews/" + review.getId() + "/delete", Map.of())))
                .endsWith("#reviews");
        assertThat(reviews.count()).isZero();
    }

    @Test
    void aSecretQuestionIsReadOnlyByItsAskerAndTheShopAnswersIt() throws Exception {
        var asker = "shop-fb-asker";
        var other = "shop-fb-other";
        var admin = "shop-fb-admin2";
        members().member(asker, MEMBER_PASSWORD, "문의하는이");
        members().member(other, MEMBER_PASSWORD, "문의구경꾼");
        members().admin(admin, ADMIN_PASSWORD, AdminRole.SUPER_ADMIN);
        var product = product("문의 서버");

        assertThat(page("/shop/items/" + product + "?tab=questions", null, null).body())
                .contains("아직 문의가 없어요", "로그인</a>하면 문의를").doesNotContain("문의 남기기");
        assertThat(location(post(asker, "/shop/items/" + product + "/questions",
                Map.of("content", "레일 키트가 2U 랙에도 맞나요?", "secret", "true")))).endsWith("#questions");
        assertThat(location(post(asker, "/shop/items/" + product + "/questions", Map.of("content", "재고 언제 들어와요?"))))
                .endsWith("#questions");
        var secret = questions.findAll().stream().filter(question -> question.isSecret()).findFirst().orElseThrow();

        assertThat(page("/shop/items/" + product + "?tab=questions", other, MEMBER_PASSWORD).body())
                .contains("쓴 분과 쇼핑몰만 볼 수 있어요", "재고 언제 들어와요?", "문***이", "문의 2", "답변 대기")
                .doesNotContain("레일 키트");
        assertThat(page("/shop/items/" + product + "?tab=questions", asker, MEMBER_PASSWORD).body()).contains("레일 키트가 2U 랙에도 맞나요?");
        assertThat(send(request("/shop/api/v1/products/" + product + "/questions")).body())
                .contains("\"readable\":false", "\"content\":null").doesNotContain("레일 키트");

        assertThat(page("/shop-admin/shop-reviews", admin, ADMIN_PASSWORD).body())
                .contains("답변 대기 문의 2", "레일 키트가 2U 랙에도 맞나요?", "문의하는이(shop-fb-asker)");
        assertThat(sendJson("PUT", "/api/admin/shop/questions/" + secret.getId() + "/answer", admin, ADMIN_PASSWORD,
                "{\"text\":\"네, 맞아요.\"}").statusCode()).isEqualTo(204);
        assertThat(page("/shop/my-questions", asker, MEMBER_PASSWORD).body())
                .contains("문의 서버", "레일 키트가 2U 랙에도 맞나요?", "쇼핑몰 답변", "네, 맞아요.", "답변 완료");
        assertThat(page("/shop-admin/shop-reviews", admin, ADMIN_PASSWORD).body())
                .contains("답변 대기 문의 1").doesNotContain("레일 키트가");

        // At most five waiting questions per product and member.
        for (var i = 0; i < 4; i++) {
            post(asker, "/shop/items/" + product + "/questions", Map.of("content", "더 묻기 " + i));
        }
        assertThat(questions.count()).isEqualTo(6);
        post(asker, "/shop/items/" + product + "/questions", Map.of("content", "여섯째"));
        assertThat(questions.count()).isEqualTo(6);
    }

    private Long product(String name) {
        var category = categories.save(new ShopCategory(name + " 분류", 1));
        return products.save(new ShopProduct(category.getId(), name, "", 50_000, 0, 10)).getId();
    }

    private Long order(String user, Long productId) {
        var userId = members().id(user);
        cart.add(userId, productId, null, false, 1);
        return shopOrders.place(userId, new OrderRequest("홍길동", "010-1111-2222", "06000", "서울시 후기로 1", "2층",
                null, null, "홍길동", true, true, null, null, null, null, null)).getId();
    }
}
