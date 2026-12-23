package com.javaboard.shop.dto;

import java.time.Instant;

/**
 * A question on the product page and in the app: the asker's nickname with its middle hidden; a secret question shows
 * its text and answer only to the asker ({@code readable}; otherwise both are null).
 */
public record QuestionView(Long id, String name, boolean secret, boolean readable, String content, String answer,
                           Instant createdAt, boolean answered, boolean mine, Long productId, String productName) {
}
