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
 * One option of a product: a choice (선택 옵션, one combination such as "Xeon E-2334 / 32GB" whose {@code price} is
 * added to the product's) or an extra (추가 상품, something bought beside it for {@code price}). Each has its own stock;
 * one not {@code onSale} cannot be put in a cart.
 */
@Entity
@Table(name = "shop_product_options")
public class ShopProductOption {

    /** Between the values of a choice's label ("Xeon E-2334 / 32GB"). */
    public static final String VALUE_SEPARATOR = " / ";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(nullable = false)
    private boolean extra;

    @Column(nullable = false, length = 200)
    private String label;

    @Column(nullable = false)
    private long price;

    @Column(nullable = false)
    private int stock;

    @Column(name = "on_sale", nullable = false)
    private boolean onSale;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShopProductOption() {
    }

    public ShopProductOption(Long productId, boolean extra) {
        this.productId = productId;
        this.extra = extra;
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

    public void change(String label, long price, int stock, boolean onSale, int sortOrder) {
        this.label = label;
        this.price = price;
        this.stock = stock;
        this.onSale = onSale;
        this.sortOrder = sortOrder;
    }

    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public boolean isExtra() { return extra; }
    public String getLabel() { return label; }
    public long getPrice() { return price; }
    public int getStock() { return stock; }
    public boolean isOnSale() { return onSale; }
    public int getSortOrder() { return sortOrder; }
}
