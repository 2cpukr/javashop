package com.javaboard.shop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * A card order's payment at the PG: the order number sent to it ({@code pgOrderId}), and once approved its payment key,
 * method, card company, approval number and receipt; {@code canceledAmount} is what was given back through the PG.
 * Card numbers and the like stay at the PG.
 */
@Entity
@Table(name = "shop_payments")
public class ShopPayment {

    public static final String TOSS = "TOSS";

    @Id
    @Column(name = "order_id")
    private Long orderId;

    @Column(nullable = false, length = 20)
    private String provider;

    @Column(name = "pg_order_id", nullable = false, length = 64, unique = true)
    private String pgOrderId;

    @Column(nullable = false)
    private long amount;

    @Column(name = "payment_key", length = 200)
    private String paymentKey;

    @Column(length = 30)
    private String method;

    @Column(name = "card_company", length = 30)
    private String cardCompany;

    @Column(name = "approval_number", length = 30)
    private String approvalNumber;

    @Column(name = "receipt_url", length = 500)
    private String receiptUrl;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "canceled_amount", nullable = false)
    private long canceledAmount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShopPayment() {
    }

    public ShopPayment(Long orderId, String provider, String pgOrderId, long amount) {
        this.orderId = orderId;
        this.provider = provider;
        this.pgOrderId = pgOrderId;
        this.amount = amount;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    /** The PG approved it. */
    public void approve(String paymentKey, String method, String cardCompany, String approvalNumber, String receiptUrl,
                        Instant approvedAt) {
        this.paymentKey = paymentKey;
        this.method = cut(method, 30);
        this.cardCompany = cut(cardCompany, 30);
        this.approvalNumber = cut(approvalNumber, 30);
        this.receiptUrl = receiptUrl != null && receiptUrl.startsWith("https://") ? cut(receiptUrl, 500) : null;
        this.approvedAt = approvedAt;
    }

    public void canceled(long amount) {
        this.canceledAmount += amount;
    }

    public boolean approved() {
        return paymentKey != null;
    }

    /** What can still be given back through the PG. */
    public long cancelable() {
        return approved() ? amount - canceledAmount : 0;
    }

    private static String cut(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    public Long getOrderId() { return orderId; }
    public String getProvider() { return provider; }
    public String getPgOrderId() { return pgOrderId; }
    public long getAmount() { return amount; }
    public String getPaymentKey() { return paymentKey; }
    public String getMethod() { return method; }
    public String getCardCompany() { return cardCompany; }
    public String getApprovalNumber() { return approvalNumber; }
    public String getReceiptUrl() { return receiptUrl; }
    public Instant getApprovedAt() { return approvedAt; }
    public long getCanceledAmount() { return canceledAmount; }
}
