package com.javaboard.shop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

/**
 * A parcel of an order: the carrier's name and tracking address as they were when it was sent, the invoice number,
 * and when it was delivered. Its products point to it (shop_order_items.shipment_id).
 */
@Entity
@Table(name = "shop_shipments")
public class ShopShipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "carrier_name", nullable = false, length = 50)
    private String carrierName;

    @Column(name = "tracking_url", length = 300)
    private String trackingUrl;

    @Column(nullable = false, length = 50)
    private String invoice;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShopShipment() {
    }

    public ShopShipment(Long orderId, ShopCarrier carrier, String invoice) {
        this.orderId = orderId;
        change(carrier, invoice);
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

    public void change(ShopCarrier carrier, String invoice) {
        this.carrierName = carrier.getName();
        this.trackingUrl = carrier.getTrackingUrl();
        this.invoice = invoice;
    }

    public void markDelivered() {
        deliveredAt = Instant.now();
    }

    /** The carrier's tracking page of this invoice, or null when the carrier has none. */
    public String trackingLink() {
        if (trackingUrl == null || trackingUrl.isBlank()) {
            return null;
        }
        return trackingUrl.replace(ShopCarrier.INVOICE, URLEncoder.encode(invoice, StandardCharsets.UTF_8));
    }

    /** "CJ대한통운 6012-3456-7890". */
    public String label() {
        return carrierName + " " + invoice;
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public String getCarrierName() { return carrierName; }
    public String getInvoice() { return invoice; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public Instant getCreatedAt() { return createdAt; }
}
