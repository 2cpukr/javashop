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

/** A member's question about a product ({@code secret}: only they and the shop read it), with the shop's answer. */
@Entity
@Table(name = "shop_questions")
public class ShopQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 1000)
    private String content;

    @Column(nullable = false)
    private boolean secret;

    @Column(nullable = false)
    private boolean hidden;

    @Column(length = 1000)
    private String answer;

    @Column(name = "answered_at")
    private Instant answeredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShopQuestion() {
    }

    public ShopQuestion(Long productId, Long userId, String content, boolean secret) {
        this.productId = productId;
        this.userId = userId;
        this.content = content;
        this.secret = secret;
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

    /** The shop's answer; blank takes it away (back to 답변 대기). */
    public void answer(String text) {
        this.answer = text;
        this.answeredAt = text == null ? null : Instant.now();
    }

    public void hide(boolean hidden) {
        this.hidden = hidden;
    }

    public boolean answered() {
        return answer != null;
    }

    /** Whether {@code viewerId} may read it: not secret, or theirs. */
    public boolean readableBy(Long viewerId) {
        return !secret || userId.equals(viewerId);
    }

    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public Long getUserId() { return userId; }
    public String getContent() { return content; }
    public boolean isSecret() { return secret; }
    public boolean isHidden() { return hidden; }
    public String getAnswer() { return answer; }
    public Instant getAnsweredAt() { return answeredAt; }
    public Instant getCreatedAt() { return createdAt; }
}
