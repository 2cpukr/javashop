package com.javaboard.shop.service;

import com.javaboard.domain.audit.AuditOrigin;
import com.javaboard.repository.common.NewTransaction;
import com.javaboard.service.emergency.EmergencyAlerts;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.ShopAuditLog;
import com.javaboard.shop.repository.ShopAuditLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Tells the shop's administrators at once: a row in the shop's log (not javaboard's admin alerts) and Telegram, through
 * javaboard but without a record there. In its own transaction, never throwing.
 */
@Component
public class ShopAlerts {

    private static final Logger log = LoggerFactory.getLogger(ShopAlerts.class);

    private final ShopAuditLogRepository logs;
    private final EmergencyAlerts emergency;
    private final NewTransaction transaction;

    public ShopAlerts(ShopAuditLogRepository logs, EmergencyAlerts emergency, NewTransaction transaction) {
        this.logs = logs;
        this.emergency = emergency;
        this.transaction = transaction;
    }

    /** {@code kind} names the alert in the log; {@code receives} is the Telegram alert its receivers chose. */
    public void raise(String kind, String receives, String title, String message) {
        try {
            transaction.run(() -> logs.save(new ShopAuditLog(ShopAuditAction.SHOP_ALERT, null, kind,
                    title + "\n" + message, AuditOrigin.NONE)));
        } catch (RuntimeException e) {
            log.error("Shop alert {} not kept: {}", kind, e.toString());
        }
        tell(receives, title, message);
    }

    /** Telegram only, for what is in the shop's log already. */
    public void tell(String receives, String title, String message) {
        emergency.sendWithoutDatabase(receives, title, message);
    }
}
