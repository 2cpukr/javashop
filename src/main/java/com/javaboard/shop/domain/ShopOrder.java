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
import java.time.LocalDate;

/**
 * An order: who receives it and where, the installation date when a line asks for installation, how it is paid and
 * its totals in won. The lines are {@link ShopOrderItem}s, keeping the names and prices of the moment.
 */
@Entity
@Table(name = "shop_orders")
public class ShopOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.AWAITING_DEPOSIT;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 20)
    private PaymentMethod paymentMethod;

    @Column(name = "depositor_name", length = 30)
    private String depositorName;

    @Column(name = "recipient_name", nullable = false, length = 30)
    private String recipientName;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(nullable = false, length = 10)
    private String postcode;

    @Column(nullable = false, length = 200)
    private String address1;

    @Column(length = 200)
    private String address2;

    @Column(name = "install_date")
    private LocalDate installDate;

    @Column(name = "install_request", length = 200)
    private String installRequest;

    @Column(name = "goods_total", nullable = false)
    private long goodsTotal;

    @Column(name = "install_total", nullable = false)
    private long installTotal;

    @Column(name = "shipping_total", nullable = false)
    private long shippingTotal;

    @Column(name = "extra_shipping", nullable = false)
    private long extraShipping;

    @Column(name = "extra_shipping_region", length = 50)
    private String extraShippingRegion;

    @Column(name = "discount_total", nullable = false)
    private long discountTotal;

    @Column(nullable = false)
    private long total;

    @Column(name = "deposit_due_at")
    private Instant depositDueAt;

    @Column(name = "canceled_at")
    private Instant canceledAt;

    /** The installation visit the shop set: its day, its time ("오전", "14시") and the technician. */
    @Column(name = "visit_date")
    private LocalDate visitDate;

    @Column(name = "visit_time", length = 20)
    private String visitTime;

    @Column(length = 50)
    private String technician;

    @Column(name = "installed_at")
    private Instant installedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "cash_receipt_type", length = 10)
    private CashReceipt cashReceipt;

    @Column(name = "cash_receipt_number", length = 20)
    private String cashReceiptNumber;

    @Column(name = "cash_receipt_issued_at")
    private Instant cashReceiptIssuedAt;

    /** When it was finished (완료) or canceled: the 받는 분 정보 보관 counts from here. */
    @Column(name = "closed_at")
    private Instant closedAt;

    /** When the recipient was masked (ShopAddressRetention); null while it is kept. */
    @Column(name = "masked_at")
    private Instant maskedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShopOrder() {
    }

    public ShopOrder(Long userId, Recipient recipient, LocalDate installDate, String installRequest,
                     PaymentMethod paymentMethod, String depositorName) {
        this.userId = userId;
        this.recipientName = recipient.name();
        this.phone = recipient.phone();
        this.postcode = recipient.postcode();
        this.address1 = recipient.address1();
        this.address2 = recipient.address2();
        this.installDate = installDate;
        this.installRequest = installRequest;
        this.paymentMethod = paymentMethod;
        this.depositorName = depositorName;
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

    /**
     * The money of the order: goods, installation, shipping and the extra fee of the address's region
     * ({@code extraRegion} its name, null without), less what its coupons took off.
     */
    /** The 현금영수증 the member asked for (none: null). */
    public void askCashReceipt(CashReceipt kind, String number) {
        this.cashReceipt = kind;
        this.cashReceiptNumber = kind == null ? null : number;
    }

    /**
     * Marks the 현금영수증 issued at 홈택스; false when none was asked or it already was. A masked order kept the number
     * only for this, so it is cleared now.
     */
    public boolean markCashReceiptIssued() {
        if (cashReceipt == null || cashReceiptIssuedAt != null) {
            return false;
        }
        cashReceiptIssuedAt = Instant.now();
        if (masked()) {
            cashReceiptNumber = null;
        }
        return true;
    }

    public CashReceipt getCashReceipt() { return cashReceipt; }
    public String getCashReceiptNumber() { return cashReceiptNumber; }
    public Instant getCashReceiptIssuedAt() { return cashReceiptIssuedAt; }

    public void setTotals(long goods, long install, long shipping, long extra, String extraRegion, long discount,
                          Instant depositDueAt) {
        this.goodsTotal = goods;
        this.installTotal = install;
        this.shippingTotal = shipping;
        this.extraShipping = extra;
        this.extraShippingRegion = extraRegion;
        this.discountTotal = discount;
        this.total = goods + install + shipping + extra - discount;
        this.depositDueAt = depositDueAt;
    }

    /** Whether the shop may send, schedule or finish things now (paid and not yet done or canceled). */
    public boolean deliverable() {
        return status == OrderStatus.PAID || status == OrderStatus.PREPARING || status == OrderStatus.SHIPPING;
    }

    /** Moves a paid or preparing order to 배송·설치 when something is sent or scheduled; true when it moved. */
    public boolean startDelivery() {
        if (status == OrderStatus.PAID || status == OrderStatus.PREPARING) {
            status = OrderStatus.SHIPPING;
            return true;
        }
        return false;
    }

    public void scheduleVisit(LocalDate day, String time, String technician) {
        this.visitDate = day;
        this.visitTime = time;
        this.technician = technician;
    }

    public void markInstalled() {
        installedAt = Instant.now();
    }

    /** Whether the order has a product with installation. */
    public boolean hasInstallation() {
        return installTotal > 0 || installDate != null;
    }

    public boolean cancelable() {
        return status == OrderStatus.AWAITING_DEPOSIT;
    }

    /** Paid by card through the PG (it is 결제 대기 until the PG approves, and no one marks it paid by hand). */
    public boolean card() {
        return paymentMethod == PaymentMethod.CARD;
    }

    /** The status as the member and the administrators read it: a card order is 결제 대기·결제 완료, not 입금. */
    public String statusLabel() {
        if (card() && status == OrderStatus.AWAITING_DEPOSIT) {
            return "결제 대기";
        }
        if (card() && status == OrderStatus.PAID) {
            return "결제 완료";
        }
        return status.label();
    }

    /** The PG approved the card payment; false unless it was waiting for it. */
    public boolean markCardPaid() {
        if (!card() || status != OrderStatus.AWAITING_DEPOSIT) {
            return false;
        }
        status = OrderStatus.PAID;
        return true;
    }

    /** The step after this one (입금 대기 → 입금 확인 → 준비 → 배송·설치 → 완료), or null when there is none. */
    public OrderStatus nextStatus() {
        return switch (status) {
            case AWAITING_DEPOSIT -> card() ? null : OrderStatus.PAID;
            case PAID -> OrderStatus.PREPARING;
            case PREPARING -> OrderStatus.SHIPPING;
            case SHIPPING -> OrderStatus.DONE;
            case DONE, CANCELED -> null;
        };
    }

    /** Moves the order one step on; false (nothing changed) unless {@code next} is the step after this one. */
    public boolean advanceTo(OrderStatus next) {
        if (next == null || next != nextStatus()) {
            return false;
        }
        status = next;
        if (next == OrderStatus.DONE) {
            closedAt = Instant.now();
        }
        return true;
    }

    /** Whether the shop may still cancel it (not finished or canceled); after the deposit it refunds by hand. */
    public boolean cancelableByShop() {
        return status != OrderStatus.DONE && status != OrderStatus.CANCELED;
    }

    public void cancel() {
        status = OrderStatus.CANCELED;
        canceledAt = Instant.now();
        closedAt = canceledAt;
    }

    /**
     * Masks the recipient for good: the recipient's and the depositor's names keep their first and last letters
     * (받*분), the phone, address, installation request and 현금영수증 number are cleared. A finished order's number
     * still to be issued stays until it is ({@link #markCashReceiptIssued}). False when it was masked already.
     */
    public boolean maskRecipient() {
        if (maskedAt != null) {
            return false;
        }
        recipientName = maskName(recipientName);
        phone = "";
        postcode = "";
        address1 = "";
        address2 = null;
        installRequest = null;
        if (depositorName != null) {
            depositorName = maskName(depositorName);
        }
        if (cashReceiptIssuedAt != null || status == OrderStatus.CANCELED) {
            cashReceiptNumber = null;
        }
        maskedAt = Instant.now();
        return true;
    }

    static String maskName(String name) {
        if (name == null || name.length() < 2) {
            return "*";
        }
        if (name.length() == 2) {
            return name.charAt(0) + "*";
        }
        return name.charAt(0) + "*".repeat(name.length() - 2) + name.charAt(name.length() - 1);
    }

    public Instant getClosedAt() { return closedAt; }
    public Instant getMaskedAt() { return maskedAt; }
    public boolean masked() { return maskedAt != null; }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public OrderStatus getStatus() { return status; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public String getDepositorName() { return depositorName; }
    public String getRecipientName() { return recipientName; }
    public String getPhone() { return phone; }
    public String getPostcode() { return postcode; }
    public String getAddress1() { return address1; }
    public String getAddress2() { return address2; }
    public LocalDate getInstallDate() { return installDate; }
    public String getInstallRequest() { return installRequest; }
    public long getGoodsTotal() { return goodsTotal; }
    public long getInstallTotal() { return installTotal; }
    public long getShippingTotal() { return shippingTotal; }
    public long getDiscountTotal() { return discountTotal; }
    public long getExtraShipping() { return extraShipping; }
    public String getExtraShippingRegion() { return extraShippingRegion; }
    public long getTotal() { return total; }
    public Instant getDepositDueAt() { return depositDueAt; }
    public Instant getCanceledAt() { return canceledAt; }
    public LocalDate getVisitDate() { return visitDate; }
    public String getVisitTime() { return visitTime; }
    public String getTechnician() { return technician; }
    public Instant getInstalledAt() { return installedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
