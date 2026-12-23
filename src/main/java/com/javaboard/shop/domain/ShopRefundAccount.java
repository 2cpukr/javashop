package com.javaboard.shop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;

/**
 * The account a member gave to be refunded into: kept only for the refund and deleted {@link #KEEP} after the
 * refund or the refusal ({@code deleteAfter}). Administrators see it only through 계좌 보기, which is audited.
 */
@Entity
@Table(name = "shop_refund_accounts")
public class ShopRefundAccount {

    public static final Duration KEEP = Duration.ofDays(30);

    @Id
    @Column(name = "return_id")
    private Long returnId;

    @Column(nullable = false, length = 30)
    private String bank;

    @Column(name = "account_number", nullable = false, length = 40)
    private String accountNumber;

    @Column(nullable = false, length = 30)
    private String holder;

    @Column(name = "delete_after")
    private Instant deleteAfter;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ShopRefundAccount() {
    }

    public ShopRefundAccount(Long returnId, String bank, String accountNumber, String holder) {
        this.returnId = returnId;
        this.bank = bank;
        this.accountNumber = accountNumber;
        this.holder = holder;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }

    /** The request ended (refunded or refused): the account goes {@link #KEEP} from now. */
    public void endKeeping() {
        deleteAfter = Instant.now().plus(KEEP);
    }

    public String label() {
        return bank + " " + accountNumber + " (" + holder + ")";
    }

    public Long getReturnId() { return returnId; }
    public String getBank() { return bank; }
    public String getAccountNumber() { return accountNumber; }
    public String getHolder() { return holder; }
    public Instant getDeleteAfter() { return deleteAfter; }
}
