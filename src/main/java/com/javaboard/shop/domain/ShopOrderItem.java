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

    /** The choice or extra ordered (its stock goes back on a cancel); its name is already in {@code productName}. */
    @Column(name = "option_id")
    private Long optionId;

    @Column(name = "option_extra", nullable = false)
    private boolean optionExtra;

    /** The shipment it went in (null: not sent yet). */
    @Column(name = "shipment_id")
    private Long shipmentId;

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

    /** The option ordered: an extra's stock is its own, a choice's is also the product's. */
    public void ofOption(Long optionId, boolean extra) {
        this.optionId = optionId;
        this.optionExtra = extra;
    }

    public void sendIn(Long shipmentId) {
        this.shipmentId = shipmentId;
    }

    /** Whether it still waits to be sent by a carrier (installed products go with the installation visit). */
    public boolean unsent() {
        return !install && shipmentId == null;
    }

    /** "SSD 1TB × 2". */
    public String label() {
        return productName + " × " + quantity;
    }

    public Long getShipmentId() { return shipmentId; }
    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public Long getProductId() { return productId; }
    public String getProductName() { return productName; }
    public long getUnitPrice() { return unitPrice; }
    public boolean isInstall() { return install; }
    public long getInstallFee() { return installFee; }
    public int getQuantity() { return quantity; }
    public Long getOptionId() { return optionId; }
    public boolean isOptionExtra() { return optionExtra; }
}
