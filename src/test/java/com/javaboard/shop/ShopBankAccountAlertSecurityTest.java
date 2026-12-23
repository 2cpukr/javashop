package com.javaboard.shop;

import com.javaboard.domain.security.AdminRole;
import com.javaboard.service.emergency.EmergencyAlerts;
import com.javaboard.service.emergency.SecurityAlert;
import com.javaboard.shop.service.ShopBankAccountAlert;
import com.javaboard.shop.service.ShopSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Security: a stolen administrator account cannot quietly turn the members' deposits to another account. Every change
 * of the deposit account is told with who made it, without the account. Usernames start with "shop-bank-".
 */
class ShopBankAccountAlertSecurityTest extends ShopWebTest {

    private static final String PASSWORD = "Admin!pass12";

    @MockitoBean private EmergencyAlerts emergency;
    @Autowired private ShopSettings settings;

    @AfterEach
    void defaults() {
        settings.set(ShopSettings.BANK_ACCOUNT, "");
    }

    @Test
    void everyChangeOfTheDepositAccountIsTold() throws Exception {
        members().admin("shop-bank-admin", PASSWORD, AdminRole.SUPER_ADMIN);
        save("처음은행 000-111");
        save("다른은행 000-222");
        assertThat(alerts()).isEqualTo(2);
        verify(emergency, times(2)).sendWithoutDatabase(eq(SecurityAlert.ID), contains("shop-bank-admin"), anyString());
        verify(emergency, never()).send(anyString(), anyString(), anyString(), contains("000-222"));

        // The same account again, or another setting, is no news.
        save("다른은행 000-222");
        assertThat(alerts()).isEqualTo(2);
    }

    private void save(String account) throws Exception {
        assertThat(sendJson("PUT", "/api/admin/shop/settings", "shop-bank-admin", PASSWORD, """
                {"name":"쇼핑몰","bankAccount":"%s","depositDays":3,"signupCoupon":false}""".formatted(account))
                .statusCode()).isEqualTo(204);
    }

    private Integer alerts() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM shop_audit_logs WHERE target_id = ?", Integer.class,
                ShopBankAccountAlert.KIND);
    }
}
