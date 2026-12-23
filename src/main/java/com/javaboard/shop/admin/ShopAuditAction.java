package com.javaboard.shop.admin;

import com.javaboard.domain.audit.AuditActionType;
import com.javaboard.domain.audit.AuditLogKind;

/** The shop's audit actions, in javaboard's audit logs ({@link ShopAuditActions}). Details never hold personal data. */
public enum ShopAuditAction implements AuditActionType {
    SHOP_ORDER_PLACE(AuditLogKind.MEMBER, "POST", "/shop/orders", "SHOP_ORDER"),
    SHOP_ORDER_CANCEL(AuditLogKind.MEMBER, "POST", "/shop/orders/{id}/cancel", "SHOP_ORDER"),
    SHOP_ORDER_EXPIRE(AuditLogKind.ADMIN, "POST", "/api/admin/shop/orders/{id}/cancel", "SHOP_ORDER"),
    SHOP_ORDER_VIEW(AuditLogKind.ADMIN, "POST", "/api/admin/shop/orders/{id}/info", "SHOP_ORDER"),
    SHOP_ORDER_STATUS(AuditLogKind.ADMIN, "PUT", "/api/admin/shop/orders/{id}/status", "SHOP_ORDER"),
    SHOP_ORDER_ADMIN_CANCEL(AuditLogKind.ADMIN, "POST", "/api/admin/shop/orders/{id}/cancel", "SHOP_ORDER"),
    SHOP_PRODUCT_CREATE(AuditLogKind.ADMIN, "POST", "/api/admin/shop/products", "SHOP_PRODUCT"),
    SHOP_PRODUCT_UPDATE(AuditLogKind.ADMIN, "PUT", "/api/admin/shop/products/{id}", "SHOP_PRODUCT"),
    SHOP_CATEGORY_CREATE(AuditLogKind.ADMIN, "POST", "/api/admin/shop/categories", "SHOP_CATEGORY"),
    SHOP_CATEGORY_UPDATE(AuditLogKind.ADMIN, "PUT", "/api/admin/shop/categories/{id}", "SHOP_CATEGORY"),
    SHOP_CATEGORY_PLACE(AuditLogKind.ADMIN, "PATCH", "/api/admin/shop/categories/{id}/place", "SHOP_CATEGORY"),
    SHOP_CATEGORY_DELETE(AuditLogKind.ADMIN, "DELETE", "/api/admin/shop/categories/{id}", "SHOP_CATEGORY"),
    SHOP_SETTINGS_UPDATE(AuditLogKind.ADMIN, "PUT", "/api/admin/shop/settings", "SHOP_SETTINGS"),
    SHOP_COUPON_CREATE(AuditLogKind.ADMIN, "POST", "/api/admin/shop/coupons", "SHOP_COUPON"),
    SHOP_COUPON_UPDATE(AuditLogKind.ADMIN, "PUT", "/api/admin/shop/coupons/{id}", "SHOP_COUPON"),
    SHOP_COUPON_DELETE(AuditLogKind.ADMIN, "DELETE", "/api/admin/shop/coupons/{id}", "SHOP_COUPON"),
    SHOP_SHIPPING_REGION_CREATE(AuditLogKind.ADMIN, "POST", "/api/admin/shop/shipping-regions", "SHOP_SHIPPING_REGION"),
    SHOP_SHIPPING_REGION_UPDATE(AuditLogKind.ADMIN, "PUT", "/api/admin/shop/shipping-regions/{id}", "SHOP_SHIPPING_REGION"),
    SHOP_SHIPPING_REGION_DELETE(AuditLogKind.ADMIN, "DELETE", "/api/admin/shop/shipping-regions/{id}", "SHOP_SHIPPING_REGION"),
    SHOP_COUPON_TAKE(AuditLogKind.MEMBER, "POST", "/shop/coupons/{id}/take", "SHOP_COUPON"),
    SHOP_SHIPMENT_CREATE(AuditLogKind.ADMIN, "POST", "/api/admin/shop/orders/{id}/shipments", "SHOP_ORDER"),
    SHOP_SHIPMENT_UPDATE(AuditLogKind.ADMIN, "PUT", "/api/admin/shop/orders/{id}/shipments/{shipmentId}", "SHOP_ORDER"),
    SHOP_SHIPMENT_DELIVERED(AuditLogKind.ADMIN, "POST", "/api/admin/shop/orders/{id}/shipments/{shipmentId}/delivered", "SHOP_ORDER"),
    SHOP_INSTALL_VISIT(AuditLogKind.ADMIN, "PUT", "/api/admin/shop/orders/{id}/visit", "SHOP_ORDER"),
    SHOP_INSTALL_DONE(AuditLogKind.ADMIN, "POST", "/api/admin/shop/orders/{id}/installed", "SHOP_ORDER"),
    SHOP_CARRIER_CREATE(AuditLogKind.ADMIN, "POST", "/api/admin/shop/carriers", "SHOP_CARRIER"),
    SHOP_CARRIER_UPDATE(AuditLogKind.ADMIN, "PUT", "/api/admin/shop/carriers/{id}", "SHOP_CARRIER"),
    SHOP_CARRIER_PLACE(AuditLogKind.ADMIN, "PATCH", "/api/admin/shop/carriers/{id}/place", "SHOP_CARRIER"),
    SHOP_CARRIER_DELETE(AuditLogKind.ADMIN, "DELETE", "/api/admin/shop/carriers/{id}", "SHOP_CARRIER"),
    SHOP_CASH_RECEIPT_ISSUED(AuditLogKind.ADMIN, "POST", "/api/admin/shop/orders/{id}/cash-receipt", "SHOP_ORDER"),
    SHOP_RETURN_REQUEST(AuditLogKind.MEMBER, "POST", "/shop/orders/{id}/returns", "SHOP_ORDER"),
    SHOP_RETURN_ACCEPT(AuditLogKind.ADMIN, "POST", "/api/admin/shop/returns/{id}/accept", "SHOP_RETURN"),
    SHOP_RETURN_REJECT(AuditLogKind.ADMIN, "POST", "/api/admin/shop/returns/{id}/reject", "SHOP_RETURN"),
    SHOP_RETURN_ARRIVED(AuditLogKind.ADMIN, "POST", "/api/admin/shop/returns/{id}/arrived", "SHOP_RETURN"),
    SHOP_RETURN_REFUND(AuditLogKind.ADMIN, "POST", "/api/admin/shop/returns/{id}/refund", "SHOP_RETURN"),
    SHOP_RETURN_EXCHANGED(AuditLogKind.ADMIN, "POST", "/api/admin/shop/returns/{id}/exchanged", "SHOP_RETURN"),
    SHOP_REFUND_ACCOUNT_VIEW(AuditLogKind.ADMIN, "POST", "/api/admin/shop/returns/{id}/account", "SHOP_RETURN"),
    SHOP_ORDER_CARD_PAY(AuditLogKind.MEMBER, "GET", "/shop/pay/toss/success", "SHOP_ORDER"),
    SHOP_ORDER_CARD_CANCEL(AuditLogKind.ADMIN, "POST", "/api/admin/shop/orders/{id}/cancel", "SHOP_ORDER"),
    SHOP_ORDER_MASK(AuditLogKind.ADMIN, "POST", "/api/admin/shop/orders/{id}/mask", "SHOP_ORDER"),
    SHOP_REVIEW_WRITE(AuditLogKind.MEMBER, "POST", "/shop/orders/{id}/reviews", "SHOP_REVIEW"),
    SHOP_REVIEW_DELETE(AuditLogKind.MEMBER, "POST", "/shop/reviews/{id}/delete", "SHOP_REVIEW"),
    SHOP_QUESTION_ASK(AuditLogKind.MEMBER, "POST", "/shop/items/{id}/questions", "SHOP_QUESTION"),
    SHOP_REVIEW_REPLY(AuditLogKind.ADMIN, "PUT", "/api/admin/shop/reviews/{id}/reply", "SHOP_REVIEW"),
    SHOP_REVIEW_HIDE(AuditLogKind.ADMIN, "PUT", "/api/admin/shop/reviews/{id}/hidden", "SHOP_REVIEW"),
    SHOP_QUESTION_ANSWER(AuditLogKind.ADMIN, "PUT", "/api/admin/shop/questions/{id}/answer", "SHOP_QUESTION"),
    SHOP_QUESTION_HIDE(AuditLogKind.ADMIN, "PUT", "/api/admin/shop/questions/{id}/hidden", "SHOP_QUESTION");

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
