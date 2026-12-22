package com.javaboard.shop.admin;

import com.javaboard.domain.audit.AuditActionType;
import com.javaboard.domain.audit.AuditLogKind;

/** The shop's audit actions, in javaboard's audit logs ({@link ShopAuditActions}). Details never hold personal data. */
public enum ShopAuditAction implements AuditActionType {
    SHOP_ORDER_PLACE(AuditLogKind.MEMBER, "POST", "/shop/orders", "SHOP_ORDER"),
    SHOP_ORDER_CANCEL(AuditLogKind.MEMBER, "POST", "/shop/orders/{id}/cancel", "SHOP_ORDER"),
    SHOP_ORDER_EXPIRE(AuditLogKind.ADMIN, "POST", "/api/admin/shop/orders/{id}/cancel", "SHOP_ORDER");

    private final AuditLogKind kind;
    private final String httpMethod;
    private final String path;
    private final String targetType;

    ShopAuditAction(AuditLogKind kind, String httpMethod, String path, String targetType) {
        this.kind = kind;
        this.httpMethod = httpMethod;
        this.path = path;
        this.targetType = targetType;
    }

    @Override public AuditLogKind kind() { return kind; }
    @Override public String httpMethod() { return httpMethod; }
    @Override public String path() { return path; }
    @Override public String targetType() { return targetType; }
}
