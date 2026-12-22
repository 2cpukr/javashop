package com.javaboard.shop.dto;

import java.util.List;

/**
 * The money of a cart or an order: goods, installation, shipping (each product's fee once, however many) and the
 * total, in won.
 */
public record CartTotals(long goods, long installation, long shipping) {

    public static CartTotals of(List<CartLine> lines) {
        var goods = lines.stream().mapToLong(CartLine::goods).sum();
        var installation = lines.stream().mapToLong(CartLine::installation).sum();
        var shipping = lines.stream().filter(line -> line.shippingFee() > 0)
                .collect(java.util.stream.Collectors.toMap(CartLine::productId, CartLine::shippingFee, (a, b) -> a))
                .values().stream().mapToLong(Long::longValue).sum();
        return new CartTotals(goods, installation, shipping);
    }

    public long total() {
        return goods + installation + shipping;
    }
}
