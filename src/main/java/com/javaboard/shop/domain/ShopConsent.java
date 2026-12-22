package com.javaboard.shop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** A member agreed to the shop's terms and to the personal data its orders need (asked once, at the first order). */
@Entity
@Table(name = "shop_consents")
public class ShopConsent {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "agreed_at", nullable = false)
    private Instant agreedAt;

    protected ShopConsent() {
    }

    public ShopConsent(Long userId) {
        this.userId = userId;
        this.agreedAt = Instant.now();
    }

    public Long getUserId() { return userId; }
    public Instant getAgreedAt() { return agreedAt; }
}
