package com.javaboard.shop.domain;

/**
 * How much a coupon takes off: {@code amount} won, or {@code amount} percent rounded down to {@code roundUnit} won and
 * at most {@code maxDiscount}; never more than what it applies to, and nothing below {@code minOrder}.
 */
public record CouponDiscount(boolean rate, long amount, Long maxDiscount, int roundUnit, Long minOrder) {

    /** The won taken off {@code base}; {@code orderAmount} is what {@code minOrder} is compared with. */
    public long of(long base, long orderAmount) {
        if (base <= 0 || (minOrder != null && orderAmount < minOrder)) {
            return 0;
        }
        var off = amount;
        if (rate) {
            off = base * amount / 100;
            off = off / Math.max(roundUnit, 1) * Math.max(roundUnit, 1);
            if (maxDiscount != null) {
                off = Math.min(off, maxDiscount);
            }
        }
        return Math.max(0, Math.min(off, base));
    }

    /** "10% (최대 30,000원)", "20,000원". */
    public String label() {
        if (!rate) {
            return won(amount);
        }
        if (amount >= 100 && maxDiscount == null) {
            return "전액";
        }
        return amount + "%" + (maxDiscount == null ? "" : " (최대 " + won(maxDiscount) + ")");
    }

    public static String won(long value) {
        return String.format("%,d원", value);
    }
}
