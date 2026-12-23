package com.javaboard.shop;

import com.javaboard.domain.security.AdminRole;
import com.javaboard.service.emergency.EmergencyAlerts;
import com.javaboard.service.emergency.SecurityAlert;
import com.javaboard.shop.domain.ShopCategory;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import com.javaboard.shop.service.ShopPriceWatch;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

/**
 * Security: a stolen administrator account cannot quietly sell a product for next to nothing: the old and new prices
 * are in the audit log, and a fall to half or less is told, also in steps. Usernames start with "shop-price-".
 */
class ShopPriceWatchSecurityTest extends ShopWebTest {

    private static final String ADMIN = "shop-price-admin";
    private static final String PASSWORD = "Admin!pass12";

    @MockitoBean private EmergencyAlerts emergency;
    @Autowired private ShopCategoryRepository categories;
    @Autowired private ShopProductRepository products;

    @Test
    void pricesAreInTheLogAndAFallToHalfIsTold() throws Exception {
        members().admin(ADMIN, PASSWORD, AdminRole.SUPER_ADMIN);
        var category = categories.save(new ShopCategory("가격 분류", 1)).getId();
        var server = products.save(new ShopProduct(category, "가격 서버", "설명", 1_000_000, 0, 5)).getId();
        save(server, 700_000, null);
        save(server, 700_000, null);
        assertThat(details(server)).anyMatch(detail -> detail != null && detail.contains("price=1000000>700000"))
                .filteredOn(detail -> detail != null && detail.contains("price=")).hasSize(1);
        assertThat(alerts("가격 서버")).isEmpty();

        // The next step is not half of the last price, but of the day's.
        save(server, 500_000, null);
        assertThat(alerts("가격 서버")).singleElement().asString().contains(ADMIN, "1,000,000원에서 500,000원으로");
        verify(emergency).sendWithoutDatabase(eq(SecurityAlert.ID), contains("가격 서버"), contains("500,000원"));
        save(server, 1_000_000, null);
        assertThat(alerts("가격 서버")).hasSize(1);

        // A choice's amount counts as its price, though the product's own stays.
        var choices = products.save(new ShopProduct(category, "가격 옵션", "설명", 10_000, 0, 5)).getId();
        save(choices, 10_000, 0, 990_000);
        save(choices, 10_000, 0, 1_000);
        assertThat(details(choices)).anyMatch(detail -> detail != null && detail.contains("option 큰 것=1000000>11000"));
        assertThat(alerts("가격 옵션")).singleElement().asString().contains("큰 것 1,000,000원에서 11,000원으로");
    }

    private void save(Long id, long price, Integer small, Integer... large) throws Exception {
        var options = small == null ? "null" : """
                {"groups":[{"name":"크기","values":["작은 것","큰 것"]}],"choices":[
                 {"label":"작은 것","price":%d,"stock":5},{"label":"큰 것","price":%d,"stock":5}]}""".formatted(small, large[0]);
        var saved = sendJson("PUT", "/api/admin/shop/products/" + id, ADMIN, PASSWORD, """
                {"name":"%s","content":"설명","price":%d,"stock":5,"installAvailable":false,"visible":true,"options":%s}"""
                .formatted(products.findById(id).orElseThrow().getName(), price, options));
        assertThat(saved.statusCode()).as(saved.body()).isEqualTo(200);
    }

    private List<String> details(Long id) {
        return jdbcTemplate.queryForList("SELECT detail FROM shop_audit_logs WHERE action = 'SHOP_PRODUCT_UPDATE' "
                + "AND target_id = ? ORDER BY id", String.class, id.toString());
    }

    private List<String> alerts(String product) {
        return jdbcTemplate.queryForList("SELECT detail FROM shop_audit_logs WHERE target_id = ? AND detail LIKE ?", String.class,
                ShopPriceWatch.KIND, "%" + product + "%");
    }
}
