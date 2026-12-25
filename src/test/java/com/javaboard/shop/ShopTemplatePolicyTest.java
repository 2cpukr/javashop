package com.javaboard.shop;

import com.javaboard.config.TemplatePolicy;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The shop's templates follow javaboard's Content-Security-Policy rules (no inline scripts or styles, no on* handlers,
 * assets through th:src/th:href), checked with javaboard's own rules, and every full page names the site's language.
 * No button is red, as on javaboard: deleting and the like ask first, so the button need not warn.
 */
class ShopTemplatePolicyTest {

    private static final Path TEMPLATES = Path.of("src/main/resources/templates/shop");
    private static final Path ADMIN_TEMPLATES = Path.of("src/main/resources/templates/admin/shop");
    /** A whole button tag; a {@code >} inside an attribute value does not end it. */
    private static final Pattern BUTTON = Pattern.compile("<button\\b(?:\"[^\"]*\"|[^>\"])*>");
    private static final Pattern RED = Pattern.compile("[\\w:-]*(?:rose|red)-\\d+");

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

    @Test
    void noButtonIsRed() throws Exception {
        var red = new ArrayList<String>();
        try (var files = Stream.concat(Files.walk(TEMPLATES), Files.walk(ADMIN_TEMPLATES))) {
            for (var page : files.filter(file -> file.toString().endsWith(".html")).toList()) {
                BUTTON.matcher(Files.readString(page)).results()
                        .flatMap(button -> RED.matcher(button.group()).results())
                        .forEach(match -> red.add(page + ": " + match.group()));
            }
        }
        assertThat(red).as("deleting asks first, so its button looks like the ones beside it").isEmpty();
    }
}
