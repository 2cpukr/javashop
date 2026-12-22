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
    /** The account for bank transfers, shown after an order (e.g. "○○은행 000-000000 (예금주 ○○○)"). */
    public static final String BANK_ACCOUNT = "shop.bank_account";
    /** Days to pay a bank-transfer order before it is canceled by itself. */
    public static final String DEPOSIT_DAYS = "shop.deposit_days";
    public static final int DEFAULT_DEPOSIT_DAYS = 3;

    private final ShopSettingRepository settings;

    public ShopSettings(ShopSettingRepository settings) {
        this.settings = settings;
    }

    @Transactional(readOnly = true)
    public String get(String key, String defaultValue) {
        return settings.findById(key).map(ShopSetting::getSettingValue).orElse(defaultValue);
    }

    /** A whole number setting; an unsaved or unreadable value reads as the default. */
    @Transactional(readOnly = true)
    public int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(get(key, String.valueOf(defaultValue)).strip());
        } catch (NumberFormatException unreadable) {
            return defaultValue;
        }
    }

    @Transactional
    public void set(String key, String value) {
        settings.findById(key).ifPresentOrElse(setting -> setting.setSettingValue(value),
                () -> settings.save(new ShopSetting(key, value)));
    }
}
