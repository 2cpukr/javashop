package com.javaboard.shop.dto;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The coupons a member chose on the order form, by coupon id: one per cart line (cart line id to coupon id), and one
 * each off the order amount, shipping and installation. Any of them may be missing.
 */
public record CouponChoice(Map<Long, Long> lines, Long order, Long shipping, Long install) {

    public static final CouponChoice NONE = new CouponChoice(Map.of(), null, null, null);

    public CouponChoice {
        lines = lines == null ? Map.of() : Map.copyOf(withoutEmpty(lines));
    }

    /** From the web form: {@code lineCoupon} values are "cart line id:coupon id" (empty for none). */
    public static CouponChoice ofForm(List<String> lineCoupons, Long order, Long shipping, Long install) {
        var lines = new LinkedHashMap<Long, Long>();
        for (var value : lineCoupons == null ? List.<String>of() : lineCoupons) {
            var parts = value == null ? new String[0] : value.split(":");
            if (parts.length == 2 && !parts[1].isBlank()) {
                try {
                    lines.put(Long.valueOf(parts[0].strip()), Long.valueOf(parts[1].strip()));
                } catch (NumberFormatException ignored) {
                    // not a choice the form makes
                }
            }
        }
        return new CouponChoice(lines, order, shipping, install);
    }

    public boolean empty() {
        return lines.isEmpty() && order == null && shipping == null && install == null;
    }

    private static Map<Long, Long> withoutEmpty(Map<Long, Long> lines) {
        var kept = new LinkedHashMap<Long, Long>();
        lines.forEach((line, coupon) -> {
            if (line != null && coupon != null) {
                kept.put(line, coupon);
            }
        });
        return kept;
    }
}
