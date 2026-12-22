package com.javaboard.shop.config;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

/**
 * Lets Flyway apply a javaboard (or site) migration numbered below the shop's {@code V2000__} ones after those ran:
 * javaboard keeps adding small numbers, and without this a site with a shop would refuse to start. Added last, so a
 * site's own {@code spring.flyway.out-of-order} still decides.
 */
public class ShopDatabaseDefaults implements EnvironmentPostProcessor {

    static final String SOURCE = "javashopDefaults";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        environment.getPropertySources().addLast(new MapPropertySource(SOURCE, Map.of("spring.flyway.out-of-order", "true")));
    }
}
