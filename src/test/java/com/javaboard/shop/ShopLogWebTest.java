package com.javaboard.shop;

import com.javaboard.domain.audit.AuditOrigin;
import com.javaboard.domain.security.AclPermission;
import com.javaboard.domain.security.AclPolicy;
import com.javaboard.domain.security.AclSubjectType;
import com.javaboard.domain.security.AdminRole;
import com.javaboard.security.menu.AdminMenuAccess;
import com.javaboard.service.errorlog.NotFoundCounter;
import com.javaboard.service.modulelog.ModuleLogRecord;
import com.javaboard.shop.admin.ShopActor;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.admin.ShopLogKind;
import com.javaboard.shop.domain.ShopAuditLog;
import com.javaboard.shop.domain.ShopCategory;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.repository.ShopAuditLogRepository;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import com.javaboard.shop.service.ShopLogRetention;
import com.javaboard.shop.service.ShopMemberDataCleaner;
import com.javaboard.shop.service.ShopModuleLogs;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The shop's own log: nothing of the shop in javaboard's audit logs, members masked until asked for, and each kind kept
 * its own years. Usernames start with "shop-log-".
 */
class ShopLogWebTest extends ShopWebTest {

    private static final String PASSWORD = "Admin!pass12";

    @Autowired private ShopCategoryRepository categories;
    @Autowired private ShopProductRepository products;
    @Autowired private ShopAuditLogRepository rows;
    @Autowired private ShopLogRetention retention;
    @Autowired private ShopMemberDataCleaner cleaner;
    @Autowired private ShopModuleLogs moduleLogs;
    @Autowired private NotFoundCounter notFound;
    @Autowired private TransactionTemplate transaction;

    @Test
    void theShopsLogIsApartFromTheSitesAndMasksMembers() throws Exception {
        var admin = "shop-log-admin";
        var member = "shop-log-member";
        members().admin(admin, PASSWORD, AdminRole.SUPER_ADMIN);
        members().member(member, MEMBER_PASSWORD, "로그회원");
        assertThat(sendJson("POST", "/api/admin/shop/categories", admin, PASSWORD, "{\"name\":\"로그 분류\"}").statusCode())
                .isBetween(200, 204);
        var category = categories.save(new ShopCategory("로그 상품 분류", 1)).getId();
        var product = products.save(new ShopProduct(category, "로그 상품", "설명", 1_000, 0, 5));
        post(member, "/shop/cart", Map.of("productId", product.getId().toString(), "quantity", "1"));
        assertThat(post(member, "/shop/orders", orderFields(false)).statusCode()).isEqualTo(302);

        assertThat(jdbcTemplate.queryForObject("SELECT (SELECT COUNT(*) FROM admin_audit_logs WHERE action LIKE 'SHOP%') "
                + "+ (SELECT COUNT(*) FROM member_audit_logs WHERE action LIKE 'SHOP%')", Long.class)).isZero();
        assertThat(page("/admin/audit-logs", admin, PASSWORD).body()).doesNotContain("SHOP_");

        var trade = page("/shop-admin/shop-logs?kind=commerce&q=" + member, admin, PASSWORD).body();
        assertThat(trade).contains("주문하기", "sh*", "개인정보 보기", "일반 1년, 보안 2년, 상거래 6년").doesNotContain("분류 추가</span>");
        assertThat(trade.replace("value=\"" + member + "\"", "").replace("q=" + member, "")).doesNotContain(member);
        assertThat(page("/shop-admin/shop-logs?kind=general&q=" + admin, admin, PASSWORD).body()).contains("분류 추가", admin);

        var id = jdbcTemplate.queryForObject("SELECT id FROM shop_audit_logs WHERE username = ? AND action = 'SHOP_ORDER_PLACE'",
                Long.class, member);
        assertThat(sendJson("POST", "/api/admin/shop/logs/" + id + "/member", admin, PASSWORD, "").body()).contains(member, "127.0.0.1");
        assertThat(actions(admin)).contains("SHOP_LOG_VIEW");

        // Purged for good: the row stays without who it was.
        transaction.executeWithoutResult(status -> {
            jdbcTemplate.update("UPDATE users SET username = '삭제된 회원$log' WHERE id = ?", members().id(member));
            cleaner.clean(jdbcTemplate.queryForObject("SELECT id FROM users WHERE username = '삭제된 회원$log'", Long.class));
        });
        assertThat(jdbcTemplate.queryForMap("SELECT username, ip_address FROM shop_audit_logs WHERE id = ?", id))
                .containsEntry("USERNAME", "삭제된 회원$log").containsEntry("IP_ADDRESS", null);
    }

    @Test
    void whatJavaboardRecordsAboutTheShopsAddressesIsTheShopsToo() throws Exception {
        var admin = "shop-log-door";
        members().admin(admin, PASSWORD, AdminRole.SUPER_ADMIN);
        members().member("shop-log-curious", MEMBER_PASSWORD, "기웃회원");
        assertThat(sendJson("GET", "/api/admin/shop/logs/1/trace", "shop-log-curious", MEMBER_PASSWORD, "").statusCode())
                .isIn(401, 403, 404);
        long before = coreRows();
        try (var client = browser()) {
            submitLogin(client, "/shop-admin/login", admin, "wrong-password");
        }
        try (var client = browser()) {
            submitLogin(client, "/shop-admin/login", admin, PASSWORD);
        }
        send(request("/shop/no-such-page", "shop-log-curious", MEMBER_PASSWORD));
        notFound.flush();
        assertThat(actions(admin)).contains("SHOP_SIGN_IN_FAILED", "SHOP_SIGN_IN");
        assertThat(jdbcTemplate.queryForList("SELECT detail FROM shop_audit_logs WHERE action = 'SHOP_NOT_FOUND'", String.class))
                .anyMatch(detail -> detail.contains("/shop/no-such-page"));
        // The members' own sign-in at /login is the site's; nothing else is.
        assertThat(coreRows() - before).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT action FROM security_audit_logs ORDER BY id DESC LIMIT 1", String.class))
                .isEqualTo("LOGIN_SUCCESS");

        moduleLogs.write(new ModuleLogRecord(ModuleLogRecord.Kind.SERVER_ERROR, "java.lang.IllegalStateException", "stack of it",
                true, 500, "GET", "/shop/items/1", null, "10.1.2.3", "test", 1, Instant.now()));
        var page = page("/shop-admin/shop-logs?kind=general&action=SHOP_SERVER_ERROR", admin, PASSWORD).body();
        assertThat(page).contains("500 GET /shop/items/1", "오류 자세히", "10.1.2.*").doesNotContain("stack of it", "10.1.2.3");
        var id = jdbcTemplate.queryForObject("SELECT MAX(id) FROM shop_audit_logs WHERE action = 'SHOP_SERVER_ERROR'", Long.class);
        assertThat(sendJson("GET", "/api/admin/shop/logs/" + id + "/trace", admin, PASSWORD, "").body()).contains("stack of it");
    }

    private long coreRows() {
        return jdbcTemplate.queryForObject("SELECT (SELECT COUNT(*) FROM security_audit_logs) + (SELECT COUNT(*) FROM error_logs) "
                + "+ (SELECT COUNT(*) FROM not_found_logs) + (SELECT COUNT(*) FROM admin_alerts)", Long.class);
    }

    @Test
    void theShopsAdministratorSeesOnlyWhatRunsTheShop() throws Exception {
        var keeper = "shop-log-keeper";
        var account = members().admin(keeper, PASSWORD, AdminRole.ADMIN);
        for (var permission : List.of(AclPermission.READ, AclPermission.MANAGE)) {
            aclPolicyRepository.save(AclPolicy.allow(AdminMenuAccess.RESOURCE_TYPE, "shop-logs", permission,
                    AclSubjectType.ADMIN, account.getId().toString()));
        }
        var order = rows.save(new ShopAuditLog(ShopAuditAction.SHOP_ORDER_PLACE, ShopActor.MEMBER, 77L, "shop-log-hidden", "77001",
                null, new AuditOrigin("10.7.7.7", "test")));
        moduleLogs.write(new ModuleLogRecord(ModuleLogRecord.Kind.SERVER_ERROR, "java.lang.Error", "trace", true, 500, "GET",
                "/shop/keeper-error", null, "10.7.7.8", "test", 1, Instant.now()));
        var error = jdbcTemplate.queryForObject("SELECT MAX(id) FROM shop_audit_logs WHERE action = 'SHOP_SERVER_ERROR'", Long.class);

        var page = page("/shop-admin/shop-logs", keeper, PASSWORD).body();
        assertThat(page).contains("주문하기", "#77001", "10.7.7.*", "사이트 관리자에게 확인을 요청")
                .doesNotContain("/shop/keeper-error", "개인정보 보기", "shop-log-hidden", "10.7.7.7", "쇼핑몰 관리 로그인", "서버 오류");
        for (var guess : List.of("shop-log-hidden", "10.7.7.7")) {
            assertThat(page("/shop-admin/shop-logs?q=" + guess, keeper, PASSWORD).body()).contains("조건에 맞는 기록이 없습니다.");
        }
        assertThat(page("/shop-admin/shop-logs?action=SHOP_SERVER_ERROR", keeper, PASSWORD).body()).doesNotContain("/shop/keeper-error");
        assertThat(sendJson("GET", "/api/admin/shop/logs/" + error + "/trace", keeper, PASSWORD, "").statusCode()).isEqualTo(403);
        assertThat(sendJson("POST", "/api/admin/shop/logs/" + order.getId() + "/member", keeper, PASSWORD, "").statusCode())
                .isEqualTo(403);
    }

    @Test
    void eachKindIsKeptItsYearsAndNoFewerThanItsLeast() throws Exception {
        var admin = "shop-log-keep";
        members().admin(admin, PASSWORD, AdminRole.SUPER_ADMIN);
        assertThat(page("/shop-admin/shop-settings", admin, PASSWORD).body()).contains("쇼핑몰 로그 보관", "최소 6년, 최대 10년");
        assertThat(keep(admin, 1, 2, 5)).isEqualTo(400);
        assertThat(keep(admin, 1, 1, 6)).isEqualTo(400);
        assertThat(keep(admin, 0, 2, 6)).isEqualTo(400);
        try {
            assertThat(keep(admin, 3, 2, 6)).isEqualTo(204);
            row("GENERAL", 2);
            row("GENERAL", 4);
            row("SECURITY", 1);
            row("SECURITY", 3);
            row("COMMERCE", 5);
            row("COMMERCE", 7);
            assertThat(retention.deleteExpired()).isEqualTo(3);
            assertThat(jdbcTemplate.queryForList("SELECT target_id FROM shop_audit_logs WHERE action = 'SHOP_LOG_TEST'",
                    String.class)).containsExactlyInAnyOrder("GENERAL2", "SECURITY1", "COMMERCE5");
        } finally {
            keep(admin, 1, 2, 6);
            jdbcTemplate.update("DELETE FROM shop_audit_logs WHERE action = 'SHOP_LOG_TEST'");
        }
        assertThat(retention.years()).containsEntry(ShopLogKind.GENERAL, 1).containsEntry(ShopLogKind.COMMERCE, 6);
    }

    private int keep(String admin, int general, int security, int commerce) throws Exception {
        return sendJson("PUT", "/api/admin/shop/settings/log-keep", admin, PASSWORD, "{\"general\":%d,\"security\":%d,\"commerce\":%d}"
                .formatted(general, security, commerce)).statusCode();
    }

    private void row(String kind, int yearsAgo) {
        jdbcTemplate.update("INSERT INTO shop_audit_logs (kind, actor, action, target_id, created_at) "
                + "VALUES (?, 'SYSTEM', 'SHOP_LOG_TEST', ?, ?)", kind, kind + yearsAgo,
                LocalDateTime.now(ZoneId.of("Asia/Seoul")).minusYears(yearsAgo));
    }

    private List<String> actions(String username) {
        return jdbcTemplate.queryForList("SELECT action FROM shop_audit_logs WHERE username = ?", String.class, username);
    }
}
