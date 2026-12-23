package com.javaboard.shop.dto;

import java.time.Instant;

/**
 * A review on the product page and in the app: the writer's nickname with its middle hidden, the stars, text, the
 * option they bought and the shop's reply; {@code mine}: the viewer wrote it.
 */
public record ReviewView(Long id, String name, int rating, String content, String option, Instant createdAt,
                         String reply, boolean mine) {

    /** "★★★★☆". */
    public String stars() {
        return ReviewSummary.stars(rating);
    }
}
