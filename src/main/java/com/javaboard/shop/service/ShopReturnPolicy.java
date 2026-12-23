package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.ShopSetting;
import com.javaboard.shop.dto.ReturnPolicyRequest;
import com.javaboard.shop.repository.ShopSettingRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** The shop's 반품·교환·환불 rules (shop settings), read in one query; changes are audited by key, never by value. */
@Service
@Transactional
public class ShopReturnPolicy {

    public static final String DAYS = "shop.return.days";
    public static final String SHIPPING = "shop.return.shipping";
    public static final String ADDRESS = "shop.return.address";
    public static final String GUIDE = "shop.return.guide";
    public static final int DEFAULT_DAYS = 7;
    private static final List<String> KEYS = List.of(DAYS, SHIPPING, ADDRESS, GUIDE);

    private final ShopSettingRepository settings;
    private final ShopSettings shopSettings;
    private final AuditRecorder audit;

    public ShopReturnPolicy(ShopSettingRepository settings, ShopSettings shopSettings, AuditRecorder audit) {
        this.settings = settings;
        this.shopSettings = shopSettings;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public ReturnPolicyRequest current() {
        var saved = settings.findAllById(KEYS).stream()
                .collect(Collectors.toMap(ShopSetting::getSettingKey, ShopSetting::getSettingValue));
        return new ReturnPolicyRequest(number(saved.get(DAYS), DEFAULT_DAYS, 1, 90).intValue(),
                number(saved.get(SHIPPING), 0, 0, 1_000_000), saved.getOrDefault(ADDRESS, ""),
                saved.getOrDefault(GUIDE, ""));
    }

    public void save(ReturnPolicyRequest request) {
        var keep = shopSettings.getInt(ShopAddressRetention.KEEP_DAYS, ShopAddressRetention.DEFAULT_KEEP_DAYS);
        if (request.days() >= keep) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "days",
                    "신청 기간은 받는 분 정보 보관 기간(" + keep + "일)보다 짧아야 합니다.");
        }
        var before = current();
        Map<String, String> after = Map.of(DAYS, String.valueOf(request.days()), SHIPPING, String.valueOf(request.shipping()),
                ADDRESS, request.address() == null ? "" : request.address().strip(),
                GUIDE, request.guide() == null ? "" : request.guide().strip());
        Map<String, String> was = Map.of(DAYS, String.valueOf(before.days()), SHIPPING, String.valueOf(before.shipping()),
                ADDRESS, before.address(), GUIDE, before.guide());
        for (var key : KEYS) {
            if (!Objects.equals(after.get(key), was.get(key))) {
                shopSettings.set(key, after.get(key));
                audit.recordAdminAction(ShopAuditAction.SHOP_SETTINGS_UPDATE, key);
            }
        }
    }

    private static Long number(String value, long fallback, long min, long max) {
        try {
            var read = Long.parseLong(value == null ? "" : value.strip());
            return read < min || read > max ? fallback : read;
        } catch (NumberFormatException unreadable) {
            return fallback;
        }
    }
}
