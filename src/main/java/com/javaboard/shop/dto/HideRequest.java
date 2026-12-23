package com.javaboard.shop.dto;

/** Hides a review or question from the product page (true) or shows it again (false). */
public record HideRequest(boolean hidden) {
}
