package com.javaboard.shop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A product line of the order that goes back with a 반품 or 교환 (the whole line). */
@Entity
@Table(name = "shop_return_items")
public class ShopReturnItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "return_id", nullable = false)
    private Long returnId;

    @Column(name = "order_item_id", nullable = false)
    private Long orderItemId;

    @Column(nullable = false)
    private int quantity;

    protected ShopReturnItem() {
    }

    public ShopReturnItem(Long returnId, Long orderItemId, int quantity) {
        this.returnId = returnId;
        this.orderItemId = orderItemId;
        this.quantity = quantity;
    }

    public Long getId() { return id; }
    public Long getReturnId() { return returnId; }
    public Long getOrderItemId() { return orderItemId; }
    public int getQuantity() { return quantity; }
}
