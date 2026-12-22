package com.javaboard.shop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

/** A line of an order's history: what happened, and who did it (the member, an administrator by number, or the shop itself). */
@Entity
@Table(name = "shop_order_events")
public class ShopOrderEvent {

    /** Who made the change. */
    public enum Actor { MEMBER, ADMIN, SYSTEM }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderEventKind kind;

    @Column(length = 200)
    private String detail;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_type", nullable = false, length = 10)
    private Actor actorType;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ShopOrderEvent() {
    }

    public ShopOrderEvent(Long orderId, OrderEventKind kind, String detail, Actor actorType, Long actorId) {
        this.orderId = orderId;
        this.kind = kind;
        this.detail = detail == null || detail.length() <= 200 ? detail : detail.substring(0, 200);
        this.actorType = actorType;
        this.actorId = actorId;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public OrderEventKind getKind() { return kind; }
    public String getDetail() { return detail; }
    public Actor getActorType() { return actorType; }
    public Long getActorId() { return actorId; }
    public Instant getCreatedAt() { return createdAt; }
}
