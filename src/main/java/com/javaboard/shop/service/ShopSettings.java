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
    /** The goods amount (won) from which an order ships free; 0 or unset: never. */
    public static final String FREE_SHIPPING_OVER = "shop.free_shipping_over";
    /** The sign-up coupon (ShopSignupCoupon): on, won off, minimum order, days, and the coupon members get. */
    public static final String SIGNUP_COUPON = "shop.signup_coupon";
    public static final String SIGNUP_COUPON_AMOUNT = "shop.signup_coupon.amount";
    public static final String SIGNUP_COUPON_MIN_ORDER = "shop.signup_coupon.min_order";
    public static final String SIGNUP_COUPON_DAYS = "shop.signup_coupon.days";
    public static final String SIGNUP_COUPON_ID = "shop.signup_coupon.id";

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

    /** A whole number of won; an unsaved, empty or unreadable value reads as 0. */
    @Transactional(readOnly = true)
    public long getLong(String key) {
        try {
            return Long.parseLong(get(key, "0").strip());
        } catch (NumberFormatException unreadable) {
            return 0;
        }
    }

    /** The goods amount from which an order ships free (0: never). */
    public long freeShippingOver() {
        return Math.max(getLong(FREE_SHIPPING_OVER), 0);
    }

    @Transactional
    public void set(String key, String value) {
        settings.findById(key).ifPresentOrElse(setting -> setting.setSettingValue(value),
                () -> settings.save(new ShopSetting(key, value)));
    }
}
