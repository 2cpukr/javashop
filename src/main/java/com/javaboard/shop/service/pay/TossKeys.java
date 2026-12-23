package com.javaboard.shop.service.pay;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * The 토스페이먼츠 secret key, from the server's environment only ({@code JAVASHOP_TOSS_SECRET_KEY} or
 * {@code javashop.toss.secret-key}); it is never shown, logged or saved. The admin screen learns only whether it is
 * set and whether it is a test key.
 */
@Component
public class TossKeys {

    /** 결제위젯 keys have "g" (test_gck_ / test_gsk_), API 개별 연동 keys do not (test_ck_ / test_sk_). */
    public static final Pattern CLIENT_KEY = Pattern.compile("(test|live)_g?ck_[A-Za-z0-9]{1,100}");
    private static final Pattern SECRET_KEY = Pattern.compile("(test|live)_g?sk_[A-Za-z0-9]{1,100}");

    private final String secretKey;

    public TossKeys(@Value("${javashop.toss.secret-key:${JAVASHOP_TOSS_SECRET_KEY:}}") String secretKey) {
        this.secretKey = secretKey == null ? "" : secretKey.strip();
    }

    public boolean secretSet() {
        return SECRET_KEY.matcher(secretKey).matches();
    }

    public boolean secretIsTest() {
        return secretKey.startsWith("test_");
    }

    String secret() {
        return secretKey;
    }

    /** Whether a client key fits the secret key (both test or both live, both widget or both API keys). */
    public boolean fits(String clientKey) {
        return clientKey != null && secretSet() && clientKey.startsWith(secretKey.substring(0, secretKey.indexOf('_') + 1))
                && clientKey.contains("_gck_") == secretKey.contains("_gsk_");
    }
}
