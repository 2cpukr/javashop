package com.javaboard.shop.service;

import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.dto.ShopSettingsRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The shop's settings screen. Each changed setting is audited by its key, never its value. */
@Service
@Transactional
public class ShopSettingsAdmin {

    private final ShopSettings settings;
    private final AuditRecorder audit;

    public ShopSettingsAdmin(ShopSettings settings, AuditRecorder audit) {
        this.settings = settings;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public ShopSettingsRequest current() {
        return new ShopSettingsRequest(settings.get(ShopSettings.NAME, ShopSettings.DEFAULT_NAME),
                settings.get(ShopSettings.BANK_ACCOUNT, ""),
                settings.getInt(ShopSettings.DEPOSIT_DAYS, ShopSettings.DEFAULT_DEPOSIT_DAYS));
    }

    public void save(ShopSettingsRequest request) {
        var before = current();
        var changed = new java.util.ArrayList<String>();
        var name = request.name().strip();
        var bankAccount = request.bankAccount() == null ? "" : request.bankAccount().strip();
        if (!name.equals(before.name())) {
            settings.set(ShopSettings.NAME, name);
            changed.add(ShopSettings.NAME);
        }
        if (!bankAccount.equals(before.bankAccount())) {
            settings.set(ShopSettings.BANK_ACCOUNT, bankAccount);
            changed.add(ShopSettings.BANK_ACCOUNT);
        }
        if (!request.depositDays().equals(before.depositDays())) {
            settings.set(ShopSettings.DEPOSIT_DAYS, String.valueOf(request.depositDays()));
            changed.add(ShopSettings.DEPOSIT_DAYS);
        }
        for (var key : changed) {
            audit.recordAdminAction(ShopAuditAction.SHOP_SETTINGS_UPDATE, key);
        }
    }
}
