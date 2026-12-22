package com.javaboard.shop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

/**
 * A coupon the shop's administrators made: what it takes off ({@link CouponKind}, a product or category for those
 * kinds), by how much (won, or a percent rounded down to a unit and capped), from what order amount, and how members
 * get it ({@link CouponSource}). The discount never changes once made; the name and dates may.
 */
@Entity
@Table(name = "shop_coupons")
public class ShopCoupon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private CouponSource source;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private CouponKind kind;

    @Column(name = "target_id")
    private Long targetId;

    @Column(nullable = false)
    private boolean rate;

    @Column(nullable = false)
    private long amount;

    @Column(name = "max_discount")
    private Long maxDiscount;

    @Column(name = "round_unit", nullable = false)
    private int roundUnit;

    @Column(name = "min_order")
    private Long minOrder;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "starts_on")
    private LocalDate startsOn;

    @Column(name = "ends_on")
    private LocalDate endsOn;

    @Column(name = "valid_days")
    private Integer validDays;

    @Column(name = "image_name", length = 60)
    private String imageName;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShopCoupon() {
    }

    public ShopCoupon(CouponSource source, String name, CouponKind kind, Long targetId, CouponDiscount discount) {
        this.source = source;
        this.name = name;
        this.kind = kind;
        this.targetId = targetId;
        this.rate = discount.rate();
        this.amount = discount.amount();
        this.maxDiscount = discount.maxDiscount();
        this.roundUnit = discount.roundUnit();
        this.minOrder = discount.minOrder();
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

    /** For one member ({@code null}: every member) from one day to another (ISSUE), or shown in the zone then. */
    public void setPeriod(LocalDate startsOn, LocalDate endsOn) {
        this.startsOn = startsOn;
        this.endsOn = endsOn;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public void setValidDays(Integer validDays) {
        this.validDays = validDays;
    }

    public void setImageName(String imageName) {
        this.imageName = imageName;
    }

    public void rename(String name) {
        this.name = name;
    }

    public void delete() {
        deletedAt = Instant.now();
    }

    public CouponDiscount discount() {
        return new CouponDiscount(rate, amount, maxDiscount, roundUnit, minOrder);
    }

    /** Whether the day is in its period (ISSUE: when it can be used; ZONE: when it can be taken). */
    public boolean openOn(LocalDate day) {
        return deletedAt == null && (startsOn == null || !day.isBefore(startsOn)) && (endsOn == null || !day.isAfter(endsOn));
    }

    public Long getId() { return id; }
    public CouponSource getSource() { return source; }
    public String getName() { return name; }
    public CouponKind getKind() { return kind; }
    public Long getTargetId() { return targetId; }
    public boolean isRate() { return rate; }
    public long getAmount() { return amount; }
    public Long getMaxDiscount() { return maxDiscount; }
    public int getRoundUnit() { return roundUnit; }
    public Long getMinOrder() { return minOrder; }
    public Long getUserId() { return userId; }
    public LocalDate getStartsOn() { return startsOn; }
    public LocalDate getEndsOn() { return endsOn; }
    public Integer getValidDays() { return validDays; }
    public String getImageName() { return imageName; }
    public Instant getDeletedAt() { return deletedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
