package com.javaboard.shop;

import com.javaboard.repository.common.NewTransaction;
import com.javaboard.shop.domain.OrderEventKind;
import com.javaboard.shop.domain.PaymentMethod;
import com.javaboard.shop.domain.Recipient;
import com.javaboard.shop.domain.ReturnKind;
import com.javaboard.shop.domain.ShopMemberCoupon;
import com.javaboard.shop.domain.ShopOrder;
import com.javaboard.shop.domain.ShopOrderEvent;
import com.javaboard.shop.domain.ShopOrderItem;
import com.javaboard.shop.domain.ShopPayment;
import com.javaboard.shop.domain.ShopRefundAccount;
import com.javaboard.shop.domain.ShopReturn;
import com.javaboard.shop.domain.ShopReturnItem;
import com.javaboard.shop.domain.ShopReview;
import com.javaboard.shop.domain.ShopShipment;
import com.javaboard.shop.repository.ShopCarrierRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.service.ShopOrderDeletion;
import jakarta.persistence.EntityManager;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs javaboard's and the shop's real Flyway migrations together (H2 in PostgreSQL mode, as javaboard's
 * FlywayMigrationTest does) and has Hibernate validate the shop's entities against them; the other tests use a schema
 * Hibernate makes from the entities.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:javashop-migration-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.session.jdbc.initialize-schema=never"
})
class ShopMigrationTest {

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private NewTransaction transaction;

    @Autowired
    private ShopOrderRepository orders;

    @Autowired
    private ShopCarrierRepository carriers;

    @Autowired
    private ShopOrderDeletion deletion;

    @Test
    void shopMigrationsApplyAfterTheCoreAndMatchTheEntities() {
        assertThat(flyway.info().pending()).isEmpty();
        var versions = jdbcTemplate.queryForList(
                "select \"version\" from \"flyway_schema_history\" where \"success\" = true and \"version\" is not null", String.class);
        assertThat(versions).contains("1", "2000");
        // Five carriers to choose from, each with a tracking address that takes the invoice.
        assertThat(jdbcTemplate.queryForList("select name from shop_carriers order by sort_order", String.class))
                .containsExactly("CJ대한통운", "우체국택배", "한진택배", "롯데택배", "로젠택배");
        assertThat(jdbcTemplate.queryForList("select tracking_url from shop_carriers", String.class))
                .allSatisfy(url -> assertThat(url).startsWith("https://").contains("{송장}"));
    }

    /** javaboard keeps adding migrations numbered below 2000; a site that already ran the shop's must still take them. */
    @Test
    void laterCoreMigrationsAreTakenOutOfOrder() {
        assertThat(flyway.getConfiguration().isOutOfOrder()).isTrue();
    }

    /** The migrations' foreign keys, which the entities' schema lacks: every row hanging on an old order goes first. */
    @Test
    void anOldOrderIsDeletedWithEveryRowThatRefersToIt() {
        jdbcTemplate.execute("SET REFERENTIAL_INTEGRITY FALSE"); // The member, product and coupon below do not exist.
        var order = orders.save(new ShopOrder(null, new Recipient("받는 분", "010-0000-0000", "06000", "서울시 시험로 1", ""),
                null, null, PaymentMethod.CARD, "입금자")).getId();
        var item = save(new ShopOrderItem(order, null, "옛 상품", 10_000, false, 0, 1)).getId();
        var shipment = save(new ShopShipment(order, carriers.findAll().getFirst(), "1234567890")).getId();
        jdbcTemplate.update("update shop_order_items set shipment_id = ? where id = ?", shipment, item);
        save(new ShopOrderEvent(order, OrderEventKind.values()[0], null, ShopOrderEvent.Actor.SYSTEM, null));
        save(new ShopPayment(order, "toss", "old-order", 10_000));
        var done = save(new ShopReturn(order, ReturnKind.CANCEL, null, null, 0, 0)).getId();
        save(new ShopReturnItem(done, item, 1));
        save(new ShopRefundAccount(done, "은행", "000", "예금주"));
        var review = new ShopReview(1L, item, 1L, null);
        review.write(5, "후기");
        var reviewId = save(review).getId();
        var coupon = save(new ShopMemberCoupon(1L, 1L, LocalDate.EPOCH, LocalDate.EPOCH)).getId();
        jdbcTemplate.update("update shop_member_coupons set order_id = ? where id = ?", order, coupon);
        jdbcTemplate.update("update shop_returns set status = 'REJECTED' where id = ?", done);
        jdbcTemplate.update("update shop_orders set status = 'DONE', closed_at = ? where id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(7 * 366))), order);
        jdbcTemplate.execute("SET REFERENTIAL_INTEGRITY TRUE");

        assertThat(deletion.deleteExpired()).isEqualTo(1);
        for (var table : List.of("shop_orders", "shop_order_items", "shop_shipments", "shop_order_events", "shop_payments",
                "shop_returns", "shop_return_items", "shop_refund_accounts", "shop_member_coupons")) {
            assertThat(jdbcTemplate.queryForObject("select count(*) from " + table, Long.class)).as(table).isZero();
        }
        assertThat(jdbcTemplate.queryForList("select id from shop_reviews where order_item_id is null", Long.class))
                .containsExactly(reviewId);
    }

    private <T> T save(T entity) {
        transaction.run(() -> entityManager.persist(entity));
        return entity;
    }
}
