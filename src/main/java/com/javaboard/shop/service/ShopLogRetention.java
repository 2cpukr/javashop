package com.javaboard.shop.service;

import com.javaboard.config.StorageTimeZone;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.admin.ShopLogKind;
import com.javaboard.shop.dto.LogKeepRequest;
import com.javaboard.shop.repository.ShopAuditLogRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.EnumMap;
import java.util.Map;

/**
 * How many years each kind of the shop's log is kept ({@code shop.log_keep_years.<kind>}, set in 쇼핑몰 설정, apart from
 * javaboard's log settings and never fewer than {@link ShopLogKind#leastYears()}); older rows are deleted every night.
 */
@Service
@Transactional
public class ShopLogRetention {

    static final String KEEP_YEARS = "shop.log_keep_years.";

    private final ShopAuditLogRepository logs;
    private final ShopSettings settings;
    private final ShopAudit audit;
    private final StorageTimeZone storageTimeZone;

    public ShopLogRetention(ShopAuditLogRepository logs, ShopSettings settings, ShopAudit audit,
                            StorageTimeZone storageTimeZone) {
        this.logs = logs;
        this.settings = settings;
        this.audit = audit;
        this.storageTimeZone = storageTimeZone;
    }

    @Transactional(readOnly = true)
    public Map<ShopLogKind, Integer> years() {
        var years = new EnumMap<ShopLogKind, Integer>(ShopLogKind.class);
        for (var kind : ShopLogKind.values()) {
            years.put(kind, years(kind));
        }
        return years;
    }

    private int years(ShopLogKind kind) {
        return Math.clamp(settings.getInt(KEEP_YEARS + kind.key(), kind.leastYears()), kind.leastYears(), ShopLogKind.MOST_YEARS);
    }

    public void save(LogKeepRequest request) {
        save(ShopLogKind.GENERAL, request.general());
        save(ShopLogKind.SECURITY, request.security());
        save(ShopLogKind.COMMERCE, request.commerce());
    }

    private void save(ShopLogKind kind, int years) {
        var before = years(kind);
        if (years != before) {
            settings.set(KEEP_YEARS + kind.key(), String.valueOf(years));
            audit.recordAdminAction(ShopAuditAction.SHOP_SETTINGS_UPDATE, KEEP_YEARS + kind.key(), "years=" + before + ">" + years);
        }
    }

    @Scheduled(cron = "${javashop.log.expire-cron:0 50 4 * * *}", zone = "${" + StorageTimeZone.PROPERTY + ":Asia/Seoul}")
    public int deleteExpired() {
        return deleteExpired(Instant.now());
    }

    int deleteExpired(Instant now) {
        var today = ZonedDateTime.ofInstant(now, storageTimeZone.zone());
        var deleted = 0;
        for (var kind : ShopLogKind.values()) {
            deleted += logs.deleteBefore(kind, today.minusYears(years(kind)).toInstant());
        }
        return deleted;
    }
}
