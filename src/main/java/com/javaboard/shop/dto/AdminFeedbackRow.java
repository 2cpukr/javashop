package com.javaboard.shop.dto;

import java.time.Instant;

/**
 * A question or review on the administrators' 상품 후기·문의 screen: the product, the writer's nickname, stars (0 for a
 * question), the text, the shop's answer or reply, and whether it is secret or hidden.
 */
public record AdminFeedbackRow(Long id, String productName, String writer, int rating, String content, String answer,
                               Instant createdAt, boolean secret, boolean hidden) {

    public String stars() {
        return ReviewSummary.stars(rating);
    }
}
