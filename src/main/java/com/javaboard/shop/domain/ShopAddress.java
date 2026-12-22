package com.javaboard.shop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

/** The one address a member chose to keep for their next order ("이 주소를 다음 주문에도 쓰기"). */
@Entity
@Table(name = "shop_addresses")
public class ShopAddress {

    @Id
    @Column(name = "user_id")
    private Long userId;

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

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShopAddress() {
    }

    public ShopAddress(Long userId, Recipient recipient) {
        this.userId = userId;
        keep(recipient);
    }

    public void keep(Recipient recipient) {
        this.recipientName = recipient.name();
        this.phone = recipient.phone();
        this.postcode = recipient.postcode();
        this.address1 = recipient.address1();
        this.address2 = recipient.address2();
    }

    @PrePersist
    @PreUpdate
    protected void touch() {
        updatedAt = Instant.now();
    }

    public Recipient recipient() {
        return new Recipient(recipientName, phone, postcode, address1, address2);
    }
}
