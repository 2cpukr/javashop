package com.javaboard.shop.service;

import com.javaboard.shop.domain.ShopSetting;
import com.javaboard.shop.repository.ShopSettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads and changes the shop's own settings ({@code shop_settings}); a setting never saved reads as its default. */
@Service
public class ShopSettings {

    /** The shop's name in its header and page titles. */
    public static final String NAME = "shop.name";
    public static final String DEFAULT_NAME = "쇼핑몰";

    private final ShopSettingRepository settings;

    public ShopSettings(ShopSettingRepository settings) {
        this.settings = settings;
    }

    @Transactional(readOnly = true)
    public String get(String key, String defaultValue) {
        return settings.findById(key).map(ShopSetting::getSettingValue).orElse(defaultValue);
    }

    @Transactional
    public void set(String key, String value) {
        settings.findById(key).ifPresentOrElse(setting -> setting.setSettingValue(value),
                () -> settings.save(new ShopSetting(key, value)));
    }
}
