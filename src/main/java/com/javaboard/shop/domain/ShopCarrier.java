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

/** A carrier the shop sends with; {@code trackingUrl} has {@value #INVOICE} where the invoice number goes (null: no link). */
@Entity
@Table(name = "shop_carriers")
public class ShopCarrier {

    public static final String INVOICE = "{송장}";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(name = "tracking_url", length = 300)
    private String trackingUrl;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShopCarrier() {
    }

    public ShopCarrier(String name, String trackingUrl, int sortOrder) {
        change(name, trackingUrl);
        this.sortOrder = sortOrder;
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

    public void change(String name, String trackingUrl) {
        this.name = name;
        this.trackingUrl = trackingUrl;
    }

    public void place(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getTrackingUrl() { return trackingUrl; }
    public int getSortOrder() { return sortOrder; }
}
