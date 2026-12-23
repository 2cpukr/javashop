package com.javaboard.shop.dto;

/** A member's review: stars 1 to 5 and text (1,000 letters at most). */
public record ReviewRequest(Integer rating, String content) {
}
