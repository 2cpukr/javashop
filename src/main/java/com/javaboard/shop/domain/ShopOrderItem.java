package com.javaboard.shop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One line of an order, with the product's name and prices as they were when it was ordered. */
@Entity
@Table(name = "shop_order_items")
public class ShopOrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "product_id")
    private Long productId;

    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;

    @Column(name = "unit_price", nullable = false)
    private long unitPrice;

    @Column(nullable = false)
    private boolean install;

    @Column(name = "install_fee", nullable = false)
    private long installFee;

    @Column(nullable = false)
    private int quantity;

    protected ShopOrderItem() {
    }

    public ShopOrderItem(Long orderId, Long productId, String productName, long unitPrice, boolean install,
                         long installFee, int quantity) {
        this.orderId = orderId;
        this.productId = productId;
        this.productName = productName;
        this.unitPrice = unitPrice;
        this.install = install;
        this.installFee = installFee;
        this.quantity = quantity;
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public Long getProductId() { return productId; }
    public String getProductName() { return productName; }
    public long getUnitPrice() { return unitPrice; }
    public boolean isInstall() { return install; }
    public long getInstallFee() { return installFee; }
    public int getQuantity() { return quantity; }
}
