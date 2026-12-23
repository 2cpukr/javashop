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
 * A product review: one per ordered product line the member received ({@code orderItemId}), stars 1 to 5 and text,
 * the option they bought ({@code optionLabel}); the shop may reply or hide it.
 */
@Entity
@Table(name = "shop_reviews")
public class ShopReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    /** Null once the order is deleted ({@code ShopOrderDeletion}). */
    @Column(name = "order_item_id", unique = true)
    private Long orderItemId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false)
    private int rating;

    @Column(nullable = false, length = 1000)
    private String content;

    @Column(name = "option_label", length = 200)
    private String optionLabel;

    @Column(nullable = false)
    private boolean hidden;

    @Column(length = 1000)
    private String reply;

    @Column(name = "replied_at")
    private Instant repliedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShopReview() {
    }

    public ShopReview(Long productId, Long orderItemId, Long userId, String optionLabel) {
        this.productId = productId;
        this.orderItemId = orderItemId;
        this.userId = userId;
        this.optionLabel = optionLabel;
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

    public void write(int rating, String content) {
        this.rating = rating;
        this.content = content;
    }

    /** The shop's reply; blank takes it away. */
    public void reply(String text) {
        this.reply = text;
        this.repliedAt = text == null ? null : Instant.now();
    }

    public void hide(boolean hidden) {
        this.hidden = hidden;
    }

    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public Long getOrderItemId() { return orderItemId; }
    public Long getUserId() { return userId; }
    public int getRating() { return rating; }
    public String getContent() { return content; }
    public String getOptionLabel() { return optionLabel; }
    public boolean isHidden() { return hidden; }
    public String getReply() { return reply; }
    public Instant getRepliedAt() { return repliedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
