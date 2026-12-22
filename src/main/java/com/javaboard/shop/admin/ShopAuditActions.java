package com.javaboard.shop.admin;

import com.javaboard.domain.audit.AuditActionType;
import com.javaboard.service.audit.AuditActionSource;
import org.springframework.stereotype.Component;

import java.util.List;

/** Makes the shop's audit actions known to javaboard's audit logs. */
@Component
public class ShopAuditActions implements AuditActionSource {

    @Override
    public List<? extends AuditActionType> auditActions() {
        return List.of(ShopAuditAction.values());
    }
}
