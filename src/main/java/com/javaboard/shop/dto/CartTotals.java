package com.javaboard.shop.dto;

import java.util.List;
import java.util.stream.Collectors;

/**
 * The money of a cart or an order in won: goods, installation, shipping (each product's fee once, however many; none
 * when the goods reach the shop's free-shipping amount), the extra fee of the address's region (charged even with free
 * shipping) and what coupons took off.
 */
public record CartTotals(long goods, long installation, long shippingFee, long freeShippingOver, ExtraShipping extra,
                         long discount) {

    /** {@code freeShippingOver}: the goods amount from which shipping is free (0: never). */
    public static CartTotals of(List<CartLine> lines, long freeShippingOver) {
        var goods = lines.stream().mapToLong(CartLine::goods).sum();
        var installation = lines.stream().mapToLong(CartLine::installation).sum();
        var shipping = lines.stream().filter(line -> line.shippingFee() > 0)
                .collect(Collectors.toMap(CartLine::productId, CartLine::shippingFee, (a, b) -> a))
                .values().stream().mapToLong(Long::longValue).sum();
        return new CartTotals(goods, installation, shipping, Math.max(freeShippingOver, 0), ExtraShipping.NONE, 0);
    }

    public CartTotals withDiscount(long discount) {
        return new CartTotals(goods, installation, shippingFee, freeShippingOver, extra, discount);
    }

    /** The totals sent to an address in a region with an extra fee. */
    public CartTotals withExtra(ExtraShipping extra) {
        return new CartTotals(goods, installation, shippingFee, freeShippingOver, extra, discount);
    }

    public long extraShipping() {
        return extra.fee();
    }

    /** Whether the goods reached the free-shipping amount (and there was a fee to waive). */
    public boolean freeShipping() {
        return freeShippingOver > 0 && shippingFee > 0 && goods >= freeShippingOver;
    }

    /** The shipping charged. */
    public long shipping() {
        return freeShipping() ? 0 : shippingFee;
    }

    /** Whether to tell about free shipping: the shop has it and this cart has a fee. */
    public boolean freeShippingShown() {
        return freeShippingOver > 0 && shippingFee > 0;
    }

    /** How much more goods make shipping free (0 when it already is or never will be). */
    public long freeShippingLeft() {
        return freeShippingShown() && !freeShipping() ? freeShippingOver - goods : 0;
    }

    public long total() {
        return goods + installation + shipping() + extra.fee() - discount;
    }
}
