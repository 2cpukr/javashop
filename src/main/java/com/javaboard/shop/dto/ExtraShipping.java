package com.javaboard.shop.dto;

/** The extra shipping fee of an address: the region's name and the fee ({@link #NONE} outside every region). */
public record ExtraShipping(String region, long fee) {

    public static final ExtraShipping NONE = new ExtraShipping(null, 0);
}
