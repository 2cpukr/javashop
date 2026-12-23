package com.javaboard.shop.dto;

/** A member's question about a product; {@code secret}: only they and the shop read it. */
public record QuestionRequest(String content, boolean secret) {
}
