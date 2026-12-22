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
 * A product for sale. Prices are whole won. A product may offer installation ("설치까지") for {@link #getInstallFee()}
 * on top of its price; a hidden one is left out of every visitor page and API. Lists read {@code ProductCard}, never
 * this entity, so they do not load the description.
 */
@Entity
@Table(name = "shop_products")
public class ShopProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private long price;

    @Column(name = "shipping_fee", nullable = false)
    private long shippingFee;

    @Column(nullable = false)
    private int stock;

    @Column(name = "install_available", nullable = false)
    private boolean installAvailable;

    @Column(name = "install_fee", nullable = false)
    private long installFee;

    @Column(nullable = false)
    private boolean visible = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShopProduct() {
    }

    public ShopProduct(Long categoryId, String name, String description, long price, long shippingFee, int stock) {
        this.categoryId = categoryId;
        this.name = name;
        this.description = description;
        this.price = price;
        this.shippingFee = shippingFee;
        this.stock = stock;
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

    /** Changes what the shop's administrators edit (installation and visibility are set apart). */
    public void change(Long categoryId, String name, String description, long price, long shippingFee, int stock) {
        this.categoryId = categoryId;
        this.name = name;
        this.description = description;
        this.price = price;
        this.shippingFee = shippingFee;
        this.stock = stock;
    }

    /** Offers installation for the given fee, or none with {@code null}. */
    public void offerInstallation(Long fee) {
        this.installAvailable = fee != null;
        this.installFee = fee != null ? fee : 0;
    }

    public void setVisible(boolean visible) { this.visible = visible; }

    public Long getId() { return id; }
    public Long getCategoryId() { return categoryId; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public long getPrice() { return price; }
    public long getShippingFee() { return shippingFee; }
    public int getStock() { return stock; }
    public boolean isInstallAvailable() { return installAvailable; }
    public long getInstallFee() { return installFee; }
    public boolean isVisible() { return visible; }
    public boolean isSoldOut() { return stock <= 0; }
}
