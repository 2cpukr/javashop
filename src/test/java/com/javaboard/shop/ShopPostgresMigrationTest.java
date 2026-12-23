package com.javaboard.shop;

import com.javaboard.shop.domain.ShopShippingRegion;
import com.javaboard.shop.repository.ShopShippingRegionRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs javaboard's and the shop's migrations on a real PostgreSQL and has Hibernate validate the entities against them,
 * as a site's server does when it starts: H2 ({@link ShopMigrationTest}) takes types PostgreSQL refuses. Opt-in, as
 * javaboard's PostgresFlywayMigrationTest: {@code JAVABOARD_PG_TEST_URL}, {@code _USERNAME} and {@code _PASSWORD} name
 * a database where the user may create schemas and pg_trgm; everything happens in a throwaway schema. CI always runs it.
 */
@EnabledIfEnvironmentVariable(named = "JAVABOARD_PG_TEST_URL", matches = ".+")
@SpringBootTest(properties = {
        "spring.flyway.enabled=true",
        "spring.flyway.create-schemas=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.session.jdbc.initialize-schema=never"
})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ShopPostgresMigrationTest {

    /** The only kind of schema javaboard's TestDatabaseGuard lets a test use on a real database. */
    private static final String SCHEMA = "javaboard_migration_test_"
            + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ShopShippingRegionRepository regions;

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        var url = System.getenv("JAVABOARD_PG_TEST_URL");
        registry.add("spring.datasource.url", () -> url + (url.contains("?") ? "&" : "?") + "currentSchema=" + SCHEMA);
        registry.add("spring.datasource.username", () -> System.getenv("JAVABOARD_PG_TEST_USERNAME"));
        registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("JAVABOARD_PG_TEST_PASSWORD", ""));
        registry.add("spring.flyway.default-schema", () -> SCHEMA);
        registry.add("spring.flyway.schemas", () -> SCHEMA);
        registry.add("spring.jpa.properties.hibernate.default_schema", () -> SCHEMA);
    }

    @AfterAll
    void dropSchema() {
        jdbcTemplate.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
    }

    /** The context starting at all is the check: Hibernate stops it when a column's type differs. */
    @Test
    void theServerStartsOnPostgresqlWithTheShop() {
        assertThat(jdbcTemplate.queryForObject("select current_schema()", String.class)).isEqualTo(SCHEMA);
        assertThat(flyway.info().pending()).isEmpty();
        var region = regions.save(new ShopShippingRegion("제주", "63000", "63644", 3_000));
        assertThat(regions.findById(region.getId()).orElseThrow().getZipFrom()).isEqualTo("63000");
    }
}
