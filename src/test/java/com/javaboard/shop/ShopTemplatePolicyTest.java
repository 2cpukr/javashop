package com.javaboard.shop;

import com.javaboard.config.TemplatePolicy;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The shop's templates follow javaboard's Content-Security-Policy rules (no inline scripts or styles, no on* handlers,
 * assets through th:src/th:href), checked with javaboard's own rules, and every full page names the site's language.
 */
class ShopTemplatePolicyTest {

    private static final Path TEMPLATES = Path.of("src/main/resources/templates/shop");
    private static final Path ADMIN_TEMPLATES = Path.of("src/main/resources/templates/admin/shop");

    @Test
    void templatesFollowTheContentSecurityPolicy() {
        assertThat(TEMPLATES).isDirectory();
        assertThat(TemplatePolicy.templateViolations(TEMPLATES)).isEmpty();
        assertThat(TemplatePolicy.scriptViolations(Path.of("src/main/resources/static/site-ui/shop"))).isEmpty();
        assertThat(TemplatePolicy.templateViolations(ADMIN_TEMPLATES)).isEmpty();
        assertThat(TemplatePolicy.scriptViolations(Path.of("src/main/resources/static/admin/shop-ui"))).isEmpty();
    }

    @Test
    void fullPagesUseTheSiteLanguage() throws Exception {
        try (var files = Files.list(TEMPLATES)) {
            for (var page : files.filter(file -> !file.getFileName().toString().equals("fragments.html")).toList()) {
                assertThat(Files.readString(page)).as(page.toString())
                        .contains("<html lang=\"ko\" th:lang=\"${@siteLanguage.tag()}\"");
            }
        }
    }
}
