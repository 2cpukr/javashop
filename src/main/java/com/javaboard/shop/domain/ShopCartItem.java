package com.javaboard.shop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/** One line of a member's cart: a product (one of its choices, or one of its extras), with or without installation, and how many. */
@Entity
@Table(name = "shop_cart_items", uniqueConstraints = @UniqueConstraint(name = "uk_shop_cart_items_line",
        columnNames = {"user_id", "product_id", "install", "option_id"}))
public class ShopCartItem {

    public static final int MAX_QUANTITY = 99;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(nullable = false)
    private boolean install;

    /** The product's choice or extra (ShopProductOption), or null for a product without options. */
    @Column(name = "option_id")
    private Long optionId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShopCartItem() {
    }

    public ShopCartItem(Long userId, Long productId, Long optionId, boolean install, int quantity) {
        this.userId = userId;
        this.productId = productId;
        this.optionId = optionId;
        this.install = install;
        setQuantity(quantity);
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

    /** Between 1 and {@link #MAX_QUANTITY}. */
    public void setQuantity(int quantity) {
        this.quantity = Math.clamp(quantity, 1, MAX_QUANTITY);
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Long getProductId() { return productId; }
    public boolean isInstall() { return install; }
    public Long getOptionId() { return optionId; }
    public int getQuantity() { return quantity; }
}
