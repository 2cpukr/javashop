package com.javaboard.shop.dto;

/** One product in a list: what a card shows, without the description. */
public record ProductCard(Long id, Long categoryId, String name, long price, long shippingFee, int stock,
                          boolean installAvailable) {

    public boolean soldOut() {
        return stock <= 0;
    }
}
