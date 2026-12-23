package com.javaboard.shop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * A member's 반품, 교환 or 취소 request for an order, and how the shop handled it. {@code goods} is what the returned
 * products cost (the whole order for a cancel) and {@code returnShipping} what the member pays for the round trip.
 */
@Entity
@Table(name = "shop_returns")
public class ShopReturn {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ReturnKind kind;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ReturnReason reason;

    @Column(length = 500)
    private String detail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReturnStatus status = ReturnStatus.REQUESTED;

    @Column(name = "reject_reason", length = 200)
    private String rejectReason;

    @Column(name = "carrier_name", length = 50)
    private String carrierName;

    @Column(length = 50)
    private String invoice;

    @Column(nullable = false)
    private long goods;

    @Column(name = "return_shipping", nullable = false)
    private long returnShipping;

    @Column(name = "refund_amount")
    private Long refundAmount;

    @Column(name = "refunded_at")
    private Instant refundedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShopReturn() {
    }

    public ShopReturn(Long orderId, ReturnKind kind, ReturnReason reason, String detail, long goods, long returnShipping) {
        this.orderId = orderId;
        this.kind = kind;
        this.reason = reason;
        this.detail = detail;
        this.goods = goods;
        this.returnShipping = returnShipping;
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

    /** What the member should get back: the products less the round trip, never below zero. */
    public long expectedRefund() {
        return Math.max(goods - returnShipping, 0);
    }

    /** 받기: the shop takes the request and (optionally) sends a pickup. */
    public boolean accept(String carrierName, String invoice) {
        if (status != ReturnStatus.REQUESTED || kind == ReturnKind.CANCEL) {
            return false;
        }
        this.carrierName = carrierName;
        this.invoice = invoice;
        status = ReturnStatus.PICKING_UP;
        return true;
    }

    public boolean reject(String why) {
        if (status != ReturnStatus.REQUESTED && status != ReturnStatus.PICKING_UP) {
            return false;
        }
        rejectReason = why;
        status = ReturnStatus.REJECTED;
        return true;
    }

    public boolean arrive() {
        if (status != ReturnStatus.PICKING_UP) {
            return false;
        }
        status = ReturnStatus.ARRIVED;
        return true;
    }

    /** 환불 완료: a return once its products arrived, a cancel while it waits. */
    public boolean refund(long amount) {
        var ready = kind == ReturnKind.RETURN ? status == ReturnStatus.ARRIVED
                : kind == ReturnKind.CANCEL && status == ReturnStatus.REQUESTED;
        if (!ready) {
            return false;
        }
        refundAmount = amount;
        refundedAt = Instant.now();
        status = ReturnStatus.REFUNDED;
        return true;
    }

    /** 교환 끝: the new products went out (through 발송 추가). */
    public boolean exchanged() {
        if (kind != ReturnKind.EXCHANGE || status != ReturnStatus.ARRIVED) {
            return false;
        }
        status = ReturnStatus.EXCHANGED;
        return true;
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public ReturnKind getKind() { return kind; }
    public ReturnReason getReason() { return reason; }
    public String getDetail() { return detail; }
    public ReturnStatus getStatus() { return status; }
    public String getRejectReason() { return rejectReason; }
    public String getCarrierName() { return carrierName; }
    public String getInvoice() { return invoice; }
    public long getGoods() { return goods; }
    public long getReturnShipping() { return returnShipping; }
    public Long getRefundAmount() { return refundAmount; }
    public Instant getRefundedAt() { return refundedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
