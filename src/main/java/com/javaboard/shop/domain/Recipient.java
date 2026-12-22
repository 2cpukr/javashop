package com.javaboard.shop.domain;

/** Who receives an order and where: name, phone, postcode and address (the second line may be empty). */
public record Recipient(String name, String phone, String postcode, String address1, String address2) {
}
