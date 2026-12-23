package com.javaboard.shop.dto;

/** A received product of a member's order that can be reviewed, and their review of it when written. */
public record ReviewableItem(Long itemId, String name, Long reviewId, Integer rating, String content) {

    public boolean written() {
        return reviewId != null;
    }
}
