package com.javaboard.shop.service.pay;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.ShopSetting;
import com.javaboard.shop.dto.PaymentSettingsRequest;
import com.javaboard.shop.repository.ShopSettingRepository;
import com.javaboard.shop.service.ShopSettings;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Card payment settings (shop settings, read in one query): on or off, the 토스페이먼츠 client key and the minutes a
 * card order waits for its payment. Changes are audited by key, never by value.
 */
@Service
@Transactional
public class ShopPaymentSettings {

    public static final String ENABLED = "shop.toss.enabled";
    public static final String CLIENT_KEY = "shop.toss.client_key";
    public static final String WAIT_MINUTES = "shop.toss.wait_minutes";
    public static final int DEFAULT_WAIT_MINUTES = 30;
    private static final List<String> KEYS = List.of(ENABLED, CLIENT_KEY, WAIT_MINUTES);

    private final ShopSettingRepository settings;
    private final ShopSettings shopSettings;
    private final TossKeys keys;
    private final AuditRecorder audit;

    public ShopPaymentSettings(ShopSettingRepository settings, ShopSettings shopSettings, TossKeys keys,
                               AuditRecorder audit) {
        this.settings = settings;
        this.shopSettings = shopSettings;
        this.keys = keys;
        this.audit = audit;
    }

    /** The settings and what the screen says about the secret key (set or not, test or live; never its value). */
    public record View(PaymentSettingsRequest settings, boolean secretSet, boolean secretTest, boolean keysFit) {
    }

    @Transactional(readOnly = true)
    public PaymentSettingsRequest current() {
        var saved = settings.findAllById(KEYS).stream()
                .collect(Collectors.toMap(ShopSetting::getSettingKey, ShopSetting::getSettingValue));
        int minutes;
        try {
            minutes = Integer.parseInt(saved.getOrDefault(WAIT_MINUTES, "").strip());
        } catch (NumberFormatException unreadable) {
            minutes = DEFAULT_WAIT_MINUTES;
        }
        return new PaymentSettingsRequest("true".equals(saved.get(ENABLED)), saved.getOrDefault(CLIENT_KEY, ""),
                minutes < 10 || minutes > 1440 ? DEFAULT_WAIT_MINUTES : minutes);
    }

    @Transactional(readOnly = true)
    public View view() {
        var now = current();
        return new View(now, keys.secretSet(), keys.secretIsTest(), keys.fits(now.clientKey()));
    }

    /** Whether the order form offers card payment: turned on, with a client key that fits the server's secret key. */
    @Transactional(readOnly = true)
    public boolean cardReady() {
        var now = current();
        return now.enabled() && keys.fits(now.clientKey());
    }

    public void save(PaymentSettingsRequest request) {
        var clientKey = request.clientKey() == null ? "" : request.clientKey().strip();
        if (!clientKey.isEmpty() && !TossKeys.CLIENT_KEY.matcher(clientKey).matches()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "clientKey",
                    "클라이언트 키는 test_ck_, test_gck_, live_ck_, live_gck_ 중 하나로 시작합니다.");
        }
        if (request.enabled() && clientKey.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "clientKey", "카드 결제를 켜려면 클라이언트 키를 넣어 주세요.");
        }
        var before = current();
        Map<String, String> after = Map.of(ENABLED, String.valueOf(request.enabled()), CLIENT_KEY, clientKey,
                WAIT_MINUTES, String.valueOf(request.waitMinutes()));
        Map<String, String> was = Map.of(ENABLED, String.valueOf(before.enabled()), CLIENT_KEY, before.clientKey(),
                WAIT_MINUTES, String.valueOf(before.waitMinutes()));
        for (var key : KEYS) {
            if (!Objects.equals(after.get(key), was.get(key))) {
                shopSettings.set(key, after.get(key));
                audit.recordAdminAction(ShopAuditAction.SHOP_SETTINGS_UPDATE, key);
            }
        }
    }
}
