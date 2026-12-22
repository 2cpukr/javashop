package com.javaboard.shop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * A region with an extra shipping fee (제주, 울릉도 ...): an order whose postcode is in {@code zipFrom}–{@code zipTo}
 * pays {@code fee} on top of shipping, even when shipping is free.
 */
@Entity
@Table(name = "shop_extra_shipping")
public class ShopShippingRegion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(name = "zip_from", nullable = false, length = 5, columnDefinition = "CHAR(5)")
    private String zipFrom;

    @Column(name = "zip_to", nullable = false, length = 5, columnDefinition = "CHAR(5)")
    private String zipTo;

    @Column(nullable = false)
    private long fee;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShopShippingRegion() {
    }

    public ShopShippingRegion(String name, String zipFrom, String zipTo, long fee) {
        change(name, zipFrom, zipTo, fee);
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

    public void change(String name, String zipFrom, String zipTo, long fee) {
        this.name = name;
        this.zipFrom = zipFrom;
        this.zipTo = zipTo;
        this.fee = fee;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getZipFrom() { return zipFrom; }
    public String getZipTo() { return zipTo; }
    public long getFee() { return fee; }
}
