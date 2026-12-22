package com.javaboard.shop;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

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
}
