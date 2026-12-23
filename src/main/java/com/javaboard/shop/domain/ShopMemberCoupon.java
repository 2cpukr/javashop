package com.javaboard.shop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.time.LocalDate;

/**
 * A member's coupon: when they can use it, and the order it went to (with what it took off) once used. A canceled
 * order gives it back. A coupon issued to every member gets its row when a member first uses it.
 */
@Entity
@Table(name = "shop_member_coupons", uniqueConstraints = @UniqueConstraint(name = "uk_shop_member_coupons",
        columnNames = {"coupon_id", "user_id"}))
public class ShopMemberCoupon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "coupon_id", nullable = false)
    private Long couponId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    @Column(name = "ends_on", nullable = false)
    private LocalDate endsOn;

    @Column(name = "order_id")
    private Long orderId;

    @Column(nullable = false)
    private long discount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ShopMemberCoupon() {
    }

    public ShopMemberCoupon(Long couponId, Long userId, LocalDate startsOn, LocalDate endsOn) {
        this.couponId = couponId;
        this.userId = userId;
        this.startsOn = startsOn;
        this.endsOn = endsOn;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }

    public void use(Long orderId, long discount) {
        this.orderId = orderId;
        this.discount = discount;
    }

    /** The days of a coupon issued to this member, moved by the shop while unused. */
    public void movePeriod(LocalDate startsOn, LocalDate endsOn) {
        this.startsOn = startsOn;
        this.endsOn = endsOn;
    }

    public boolean usableOn(LocalDate day) {
        return orderId == null && !day.isBefore(startsOn) && !day.isAfter(endsOn);
    }

    public Long getId() { return id; }
    public Long getCouponId() { return couponId; }
    public Long getUserId() { return userId; }
    public LocalDate getStartsOn() { return startsOn; }
    public LocalDate getEndsOn() { return endsOn; }
    public Long getOrderId() { return orderId; }
    public long getDiscount() { return discount; }
    public Instant getCreatedAt() { return createdAt; }
}
