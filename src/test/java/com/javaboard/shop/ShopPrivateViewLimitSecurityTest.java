package com.javaboard.shop;

import com.javaboard.config.StorageTimeZone;
import com.javaboard.domain.security.AdminRole;
import com.javaboard.service.emergency.EmergencyAlerts;
import com.javaboard.service.emergency.SecurityAlert;
import com.javaboard.shop.domain.PaymentMethod;
import com.javaboard.shop.domain.Recipient;
import com.javaboard.shop.domain.ShopOrder;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.service.ShopPrivateViewLimit;
import com.javaboard.support.InParallel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Security: a stolen administrator account cannot read every customer's address and phone one after another. One
 * administrator opens 60 orders within an hour and 300 within a day ({@link ShopPrivateViewLimit}), refund accounts
 * alike. Usernames start with "shop-limit-".
 */
class ShopPrivateViewLimitSecurityTest extends ShopWebTest {

    private static final String PASSWORD = "Admin!pass12";

    @MockitoBean private EmergencyAlerts emergency;
    @Autowired private ShopOrderRepository orders;
    @Autowired private StorageTimeZone storageTimeZone;

    private final List<Long> made = new ArrayList<>();

    @AfterEach
    void clear() {
        orders.deleteAllById(made);
    }

    @Test
    void theSixtyFirstOrderInAnHourIsRefusedAndTold() throws Exception {
        var admin = "shop-limit-hour";
        members().admin(admin, PASSWORD, AdminRole.SUPER_ADMIN);
        seen(admin, "SHOP_ORDER_VIEW", 59, Duration.ofMinutes(30));
        var last = order();
        assertThat(open(admin, last).body()).contains("010-0000-0000");
        var refused = open(admin, order());
        assertThat(refused.statusCode()).isEqualTo(429);
        assertThat(refused.body()).contains("주문 보기는 관리자마다 1시간 60건까지").doesNotContain("010-0000-0000");
        // The same order again takes nothing; going on is told once.
        assertThat(open(admin, last).statusCode()).isEqualTo(200);
        assertThat(open(admin, order()).statusCode()).isEqualTo(429);
        assertThat(alerts(admin)).isEqualTo(1);
        verify(emergency, times(1)).send(eq(SecurityAlert.ID), anyString(), contains(admin), anyString());
        // Another administrator is not held.
        members().admin("shop-limit-other", PASSWORD, AdminRole.SUPER_ADMIN);
        assertThat(open("shop-limit-other", made.getLast()).statusCode()).isEqualTo(200);
    }

    @Test
    void theDayAndTheRefundAccountsAreCountedToo() throws Exception {
        var admin = "shop-limit-day";
        members().admin(admin, PASSWORD, AdminRole.SUPER_ADMIN);
        seen(admin, "SHOP_ORDER_VIEW", 300, Duration.ofHours(5));
        assertThat(open(admin, order()).body()).contains("하루 300건까지");
        // Counted apart: 404 for a request that is not there, until the accounts' own limit is used up.
        assertThat(sendJson("POST", "/api/admin/shop/returns/999999/account", admin, PASSWORD, "").statusCode()).isEqualTo(404);
        seen(admin, "SHOP_REFUND_ACCOUNT_VIEW", 60, Duration.ofMinutes(5));
        var account = sendJson("POST", "/api/admin/shop/returns/999999/account", admin, PASSWORD, "");
        assertThat(account.statusCode()).isEqualTo(429);
        assertThat(account.body()).contains("환불 계좌 보기는 관리자마다 1시간 60건까지");
    }

    @Test
    void askingInParallelDoesNotPassTheLimit() throws Exception {
        var admin = "shop-limit-rush";
        members().admin(admin, PASSWORD, AdminRole.SUPER_ADMIN);
        seen(admin, "SHOP_ORDER_VIEW", 55, Duration.ofMinutes(10));
        // Signed in before, so that all requests arrive together.
        assertThat(open(admin, order()).statusCode()).isEqualTo(200);
        var ids = new ArrayList<Long>();
        for (int i = 0; i < 10; i++) {
            ids.add(order());
        }
        var statuses = InParallel.run(10, n -> open(admin, ids.get(n)).statusCode());
        assertThat(statuses.stream().filter(status -> status == 200)).hasSize(4);
        assertThat(statuses).containsOnly(200, 429);
    }

    private HttpResponse<String> open(String admin, Long orderId) throws Exception {
        return sendJson("POST", "/api/admin/shop/orders/" + orderId + "/info", admin, PASSWORD, "");
    }

    private Long order() {
        var order = new ShopOrder(null, new Recipient("받는 분", "010-0000-0000", "06000", "서울시 시험로 1", ""), null, null,
                PaymentMethod.BANK_TRANSFER, "입금자");
        order.setTotals(1000, 0, 0, 0, null, 0, Instant.now().plus(Duration.ofDays(3)));
        made.add(orders.save(order).getId());
        return made.getLast();
    }

    /** {@code count} others (ids not in use) the administrator saw {@code ago}. */
    private void seen(String admin, String action, int count, Duration ago) {
        var at = LocalDateTime.ofInstant(Instant.now().minus(ago), storageTimeZone.zone());
        for (int n = 1; n <= count; n++) {
            jdbcTemplate.update("INSERT INTO admin_audit_logs (user_id, action, http_method, path, target_type, "
                    + "target_id, created_at) VALUES (?, ?, 'POST', '/api/admin/shop', 'SHOP_ORDER', ?, ?)", members().id(admin), action, "-" + n, at);
        }
    }

    private Integer alerts(String admin) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM admin_alerts WHERE kind = ? AND title LIKE ?", Integer.class,
                ShopPrivateViewLimit.KIND, "%" + admin + "%");
    }
}
