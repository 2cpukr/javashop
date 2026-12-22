package com.javaboard.shop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * An image the shop's administrators uploaded for a product: one of its photos (in order, the first one on lists) or
 * one in its description. Loose (no product) until the product is saved with it; loose ones go after a day.
 */
@Entity
@Table(name = "shop_images")
public class ShopImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id")
    private Long productId;

    @Column(name = "coupon_id")
    private Long couponId;

    @Column(name = "stored_name", nullable = false, length = 60)
    private String storedName;

    @Column(nullable = false)
    private int width;

    @Column(nullable = false)
    private int height;

    @Column(nullable = false)
    private boolean photo;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ShopImage() {
    }

    public ShopImage(String storedName, int width, int height) {
        this.storedName = storedName;
        this.width = width;
        this.height = height;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }

    /** Ties it to the product as a photo at {@code sortOrder}, or as a description image. */
    public void belongTo(Long productId, boolean photo, int sortOrder) {
        this.productId = productId;
        this.photo = photo;
        this.sortOrder = sortOrder;
    }

    /** Keeps it as the coupon zone picture of the coupon. */
    public void belongToCoupon(Long couponId) {
        this.couponId = couponId;
    }

    public Long getId() { return id; }
    public Long getCouponId() { return couponId; }
    public Long getProductId() { return productId; }
    public String getStoredName() { return storedName; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public boolean isPhoto() { return photo; }
    public int getSortOrder() { return sortOrder; }
    public Instant getCreatedAt() { return createdAt; }
}
