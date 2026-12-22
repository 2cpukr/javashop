package com.javaboard.shop.dto;

/** A cart line with what the cart and the order need of its product. */
public record CartLine(Long id, Long productId, String name, long price, boolean install, long installFee, int quantity,
                       long shippingFee, int stock, boolean available) {

    public long goods() {
        return price * quantity;
    }

    public long installation() {
        return install ? installFee * quantity : 0;
    }

    /** Whether it can still be ordered: shown, with installation still offered if chosen, and enough in stock. */
    public boolean orderable() {
        return available && stock >= quantity;
    }
}
