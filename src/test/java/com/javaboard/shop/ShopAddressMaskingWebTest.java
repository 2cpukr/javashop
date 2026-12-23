package com.javaboard.shop;

import com.javaboard.domain.security.AdminRole;
import com.javaboard.shop.domain.CashReceipt;
import com.javaboard.shop.domain.ReturnKind;
import com.javaboard.shop.domain.ShopCategory;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.domain.ShopMemberCoupon;
import com.javaboard.shop.domain.ShopReturn;
import com.javaboard.shop.domain.ShopReview;
import com.javaboard.shop.dto.OrderRequest;
import com.javaboard.shop.repository.ShopAddressRepository;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopMemberCouponRepository;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import com.javaboard.shop.repository.ShopReturnRepository;
import com.javaboard.shop.repository.ShopReviewRepository;
import com.javaboard.shop.service.ShopAddressMasking;
import com.javaboard.shop.service.ShopCart;
import com.javaboard.shop.service.ShopOrderDeletion;
import com.javaboard.shop.service.ShopOrders;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 받는 분 정보 보관: a finished order's recipient is masked once the shop's days pass (not before, not while a
 * 반품·교환·취소 is open), the member and the administrators see "가림", and the days must outlast the 반품 days.
 * Usernames start with "shop-mask-".
 */
class ShopAddressMaskingWebTest extends ShopWebTest {

    private static final String ADMIN = "shop-mask-admin";
    private static final String ADMIN_PASSWORD = "Admin!pass12";

    @Autowired private ShopCategoryRepository categories;
    @Autowired private ShopProductRepository products;
    @Autowired private ShopOrderRepository orders;
    @Autowired private ShopReturnRepository returns;
    @Autowired private ShopAddressRepository addresses;
    @Autowired private ShopCart cart;
    @Autowired private ShopOrders shopOrders;
    @Autowired private ShopAddressMasking masking;
    @Autowired private ShopOrderDeletion deletion;
    @Autowired private ShopOrderItemRepository items;
    @Autowired private ShopReviewRepository reviews;
    @Autowired private ShopMemberCouponRepository memberCoupons;

    @Test
    void aFinishedOrderIsMaskedAfterTheKeepingDaysUnlessAReturnIsOpen() throws Exception {
        var user = "shop-mask-buyer";
        members().member(user, MEMBER_PASSWORD, "가림회원");
        members().admin(ADMIN, ADMIN_PASSWORD, AdminRole.SUPER_ADMIN);
        var old = order(user);
        var recent = order(user);
        var returning = order(user);
        closed(old, 91);
        closed(recent, 10);
        closed(returning, 120);
        returns.save(new ShopReturn(returning, ReturnKind.CANCEL, null, null, 0, 0));

        assertThat(masking.maskDue()).isEqualTo(1);
        assertThat(masking.maskDue()).isZero();
        var masked = orders.findById(old).orElseThrow();
        assertThat(masked.getRecipientName()).isEqualTo("홍*동");
        assertThat(masked.getPhone()).isEmpty();
        assertThat(masked.getAddress1()).isEmpty();
        assertThat(masked.getAddress2()).isNull();
        assertThat(masked.getInstallRequest()).isNull();
        assertThat(masked.getTotal()).isEqualTo(50_000);
        assertThat(orders.findById(recent).orElseThrow().getPhone()).isEqualTo("010-1111-2222");
        assertThat(orders.findById(returning).orElseThrow().getPhone()).isEqualTo("010-1111-2222");
        // The address the member saved for their next order is theirs and stays.
        assertThat(addresses.findById(members().id(user)).orElseThrow().recipient().phone()).isEqualTo("010-1111-2222");

        assertThat(page("/shop/orders/" + old, user, MEMBER_PASSWORD).body())
                .contains("홍*동", "가림", "보관 기간이 지나 받는 분 정보를 가렸어요").doesNotContain("010-1111-2222", "서울시 가림로 1");
        assertThat(sendJson("POST", "/api/admin/shop/orders/" + old + "/info", ADMIN, ADMIN_PASSWORD, "").body())
                .contains("\"maskedAt\":\"", "\"phone\":\"\"", "받는 분 정보 가림");
    }

    /** Seven years after it finished the order goes with all that hangs on it; the review its buyer wrote stays. */
    @Test
    void anOrderIsDeletedSevenYearsAfterItFinished() {
        var user = "shop-mask-seven";
        members().member(user, MEMBER_PASSWORD, "칠년회원");
        var old = order(user);
        var recent = order(user);
        var returning = order(user);
        closed(old, 7 * 366);
        closed(recent, 7 * 365 - 10);
        closed(returning, 7 * 366);
        returns.save(new ShopReturn(returning, ReturnKind.CANCEL, null, null, 0, 0));
        var done = returns.save(new ShopReturn(old, ReturnKind.CANCEL, null, null, 0, 0)).getId();
        jdbcTemplate.update("UPDATE shop_returns SET status = 'REJECTED' WHERE id = ?", done);
        var line = items.findByOrderIdOrderById(old).getFirst();
        var review = new ShopReview(line.getProductId(), line.getId(), members().id(user), null);
        review.write(5, "오래 쓴 후기");
        var reviewId = reviews.save(review).getId();
        var coupon = memberCoupons.save(new ShopMemberCoupon(987_654L, members().id(user), LocalDate.EPOCH, LocalDate.EPOCH));
        jdbcTemplate.update("UPDATE shop_member_coupons SET order_id = ? WHERE id = ?", old, coupon.getId());

        assertThat(deletion.deleteExpired()).isEqualTo(1);
        assertThat(orders.existsById(old)).isFalse();
        assertThat(items.findByOrderIdOrderById(old)).isEmpty();
        assertThat(returns.existsById(done)).isFalse();
        assertThat(memberCoupons.existsById(coupon.getId())).isFalse();
        assertThat(reviews.findById(reviewId).orElseThrow().getOrderItemId()).isNull();
        reviews.deleteById(reviewId); // Other tests on the shared database count the reviews.
        assertThat(orders.existsById(recent)).isTrue();
        assertThat(orders.existsById(returning)).isTrue();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM shop_audit_logs WHERE action = 'SHOP_ORDER_DELETE' AND target_id = ?",
                Long.class, old.toString())).isEqualTo(1);
    }

    /** The depositor's name and the 현금영수증 number go too; a number still to be issued waits until it is. */
    @Test
    void theDepositorAndTheCashReceiptNumberAreMaskedToo() {
        var user = "shop-mask-receipt";
        members().member(user, MEMBER_PASSWORD, "영수증회원");
        var issued = receipt(order(user), true);
        var waiting = receipt(order(user), false);
        closed(issued, 91);
        closed(waiting, 91);

        masking.maskDue();
        var done = orders.findById(issued).orElseThrow();
        assertThat(done.getDepositorName()).isEqualTo("홍*동");
        assertThat(done.getCashReceiptNumber()).isNull();
        var pending = orders.findById(waiting).orElseThrow();
        assertThat(pending.masked()).isTrue();
        assertThat(pending.getDepositorName()).isEqualTo("홍*동");
        assertThat(pending.getCashReceiptNumber()).isEqualTo("01011112222");
        assertThat(pending.markCashReceiptIssued()).isTrue();
        assertThat(pending.getCashReceiptNumber()).isNull();
        orders.save(pending); // Nothing is left on the shared database's "발행 전" list.
    }

    private Long receipt(Long orderId, boolean issued) {
        var order = orders.findById(orderId).orElseThrow();
        order.askCashReceipt(CashReceipt.values()[0], "01011112222");
        if (issued) {
            order.markCashReceiptIssued();
        }
        return orders.save(order).getId();
    }

    @Test
    void theKeepingDaysOutlastTheReturnDays() throws Exception {
        var admin = "shop-mask-admin2";
        members().admin(admin, ADMIN_PASSWORD, AdminRole.SUPER_ADMIN);
        assertThat(page("/shop-admin/shop-settings", admin, ADMIN_PASSWORD).body()).contains("받는 분 정보 보관", "value=\"90\"");
        assertThat(keep(admin, 20).statusCode()).isEqualTo(400);
        assertThat(keep(admin, 40).statusCode()).isEqualTo(204);
        assertThat(returnDays(admin, 40).body()).contains("보관 기간(40일)보다 짧아야");
        assertThat(returnDays(admin, 30).statusCode()).isEqualTo(204);
        assertThat(keep(admin, 30).body()).contains("반품 신청 기간(30일)보다 길어야");
        assertThat(returnDays(admin, 7).statusCode()).isEqualTo(204);
        assertThat(keep(admin, 90).statusCode()).isEqualTo(204);
    }

    private java.net.http.HttpResponse<String> returnDays(String admin, int days) throws Exception {
        return sendJson("PUT", "/api/admin/shop/settings/returns", admin, ADMIN_PASSWORD,
                "{\"days\":" + days + ",\"shipping\":0,\"address\":\"\",\"guide\":\"\"}");
    }

    private java.net.http.HttpResponse<String> keep(String admin, int days) throws Exception {
        return sendJson("PUT", "/api/admin/shop/settings/address-keep", admin, ADMIN_PASSWORD, "{\"days\":" + days + "}");
    }

    private Long order(String user) {
        var userId = members().id(user);
        var category = categories.save(new ShopCategory("가림 분류", 1));
        var product = products.save(new ShopProduct(category.getId(), "가림 상품", "", 50_000, 0, 10));
        cart.add(userId, product.getId(), null, false, 1);
        return shopOrders.place(userId, new OrderRequest("홍길동", "010-1111-2222", "06000", "서울시 가림로 1", "2층",
                null, null, "홍길동", true, true, null, null, null, null, null)).getId();
    }

    private void closed(Long orderId, int daysAgo) {
        jdbcTemplate.update("update shop_orders set status = 'DONE', closed_at = ? where id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(daysAgo))), orderId);
    }
}
