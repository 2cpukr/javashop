package com.javaboard.shop;

import com.javaboard.shop.service.ShopSettings;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/** The shop's beans start with javaboard, and its settings live in their own table. */
@SpringBootTest
class ShopSettingsTest {

    @Autowired
    private ShopSettings settings;

    @Test
    void aSettingReadsItsDefaultUntilSavedAndThenTheSavedValue() {
        assertThat(settings.get("shop.test_name", "기본")).isEqualTo("기본");
        settings.set("shop.test_name", "첫 값");
        settings.set("shop.test_name", "바뀐 값");
        assertThat(settings.get("shop.test_name", "기본")).isEqualTo("바뀐 값");
    }
}
