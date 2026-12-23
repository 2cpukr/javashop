package com.javaboard.shop.service;

import com.javaboard.security.CurrentAdmin;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.dto.ShopSettingsRequest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The shop's settings screen. Each changed setting is audited by its key, never its value; a new deposit account is told at once. */
@Service
@Transactional
public class ShopSettingsAdmin {

    private final ShopSettings settings;
    private final ShopSignupCoupon signupCoupon;
    private final AuditRecorder audit;
    private final CurrentAdmin currentAdmin;
    private final ApplicationEventPublisher events;

    public ShopSettingsAdmin(ShopSettings settings, ShopSignupCoupon signupCoupon, AuditRecorder audit,
                             CurrentAdmin currentAdmin, ApplicationEventPublisher events) {
        this.settings = settings;
        this.signupCoupon = signupCoupon;
        this.audit = audit;
        this.currentAdmin = currentAdmin;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public ShopSettingsRequest current() {
        var freeOver = settings.freeShippingOver();
        var signup = signupCoupon.current();
        return new ShopSettingsRequest(settings.get(ShopSettings.NAME, ShopSettings.DEFAULT_NAME),
                settings.get(ShopSettings.BANK_ACCOUNT, ""),
                settings.getInt(ShopSettings.DEPOSIT_DAYS, ShopSettings.DEFAULT_DEPOSIT_DAYS),
                freeOver > 0 ? freeOver : null, signup.on(), signup.amount(), signup.minOrder(), signup.days());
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
            events.publishEvent(new ShopBankAccountAlert.Changed(currentAdmin.require().getUser().getUsername()));
        }
        if (!request.depositDays().equals(before.depositDays())) {
            settings.set(ShopSettings.DEPOSIT_DAYS, String.valueOf(request.depositDays()));
            changed.add(ShopSettings.DEPOSIT_DAYS);
        }
        if (!java.util.Objects.equals(request.freeShippingOver(), before.freeShippingOver())) {
            settings.set(ShopSettings.FREE_SHIPPING_OVER,
                    request.freeShippingOver() == null ? "" : String.valueOf(request.freeShippingOver()));
            changed.add(ShopSettings.FREE_SHIPPING_OVER);
        }
        if (signupCoupon.save(request.signupTerms())) {
            changed.add(ShopSettings.SIGNUP_COUPON);
        }
        for (var key : changed) {
            audit.recordAdminAction(ShopAuditAction.SHOP_SETTINGS_UPDATE, key);
        }
    }
}
