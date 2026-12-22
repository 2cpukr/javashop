package com.javaboard.shop.dto;

/** A category in the administrators' list, with how many products (hidden ones too) it has. */
public record AdminCategoryRow(Long id, String name, long products, boolean first, boolean last) {
}
