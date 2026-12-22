package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.domain.CouponKind;
import com.javaboard.shop.dto.CartLine;
import com.javaboard.shop.dto.CartTotals;
import com.javaboard.shop.dto.CouponChoice;
import com.javaboard.shop.dto.UsableCoupon;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * What coupons take off a cart (as 영카트 does): a product or category coupon off its cart line, then an order coupon
 * off the goods left, a shipping coupon off the shipping and an installation coupon off the installation. Each coupon
 * once, each line and each other kind with one coupon. The minimum order is compared with the line's goods for a line
 * coupon, with all the goods otherwise.
 */
public final class CouponPricing {

    /** The totals with the discount, and what each chosen coupon took off (coupon id to won). */
    public record Priced(CartTotals totals, Map<Long, Long> applied) {
    }

    /** A coupon that can go in a slot, with what it takes off there alone. */
    public record Option(UsableCoupon coupon, long discount) {
    }

    /** The coupons each slot of the order form can take: per cart line (line id), the order, shipping and installation. */
    public record Options(Map<Long, List<Option>> lines, List<Option> order, List<Option> shipping, List<Option> install) {

        public int count() {
            var ids = new HashSet<Long>();
            lines.values().forEach(options -> options.forEach(option -> ids.add(option.coupon().id())));
            for (var options : List.of(order, shipping, install)) {
                options.forEach(option -> ids.add(option.coupon().id()));
            }
            return ids.size();
        }
    }

    private CouponPricing() {
    }

    public static Options options(List<CartLine> lines, CartTotals totals, List<UsableCoupon> usable) {
        var byLine = new LinkedHashMap<Long, List<Option>>();
        for (var line : lines) {
            byLine.put(line.id(), usable.stream().filter(coupon -> coupon.fits(line))
                    .map(coupon -> new Option(coupon, coupon.discount().of(line.goods(), line.goods())))
                    .filter(option -> option.discount() > 0).toList());
        }
        return new Options(byLine, slot(usable, CouponKind.ORDER, totals.goods(), totals.goods()),
                slot(usable, CouponKind.SHIPPING, totals.shipping(), totals.goods()),
                slot(usable, CouponKind.INSTALL, totals.installation(), totals.goods()));
    }

    public static Priced price(List<CartLine> lines, CartTotals totals, List<UsableCoupon> usable, CouponChoice choice) {
        if (choice == null || choice.empty()) {
            return new Priced(totals, Map.of());
        }
        var coupons = usable.stream().collect(Collectors.toMap(UsableCoupon::id, Function.identity()));
        var linesById = lines.stream().collect(Collectors.toMap(CartLine::id, Function.identity()));
        var applied = new LinkedHashMap<Long, Long>();
        var lineOff = 0L;
        for (var entry : choice.lines().entrySet()) {
            var line = linesById.get(entry.getKey());
            var coupon = coupon(coupons, entry.getValue(), applied);
            if (line == null || !coupon.fits(line)) {
                throw refused(coupon.name() + ": 이 상품에는 쓸 수 없는 쿠폰입니다.");
            }
            lineOff += take(applied, coupon, coupon.discount().of(line.goods(), line.goods()));
        }
        var off = lineOff;
        off += slotOff(coupons, choice.order(), CouponKind.ORDER, totals.goods() - lineOff, totals.goods(), applied);
        off += slotOff(coupons, choice.shipping(), CouponKind.SHIPPING, totals.shipping(), totals.goods(), applied);
        off += slotOff(coupons, choice.install(), CouponKind.INSTALL, totals.installation(), totals.goods(), applied);
        return new Priced(totals.withDiscount(off), applied);
    }

    private static List<Option> slot(List<UsableCoupon> usable, CouponKind kind, long base, long goods) {
        var options = new ArrayList<Option>();
        for (var coupon : usable) {
            if (coupon.kind() == kind) {
                var off = coupon.discount().of(base, goods);
                if (off > 0) {
                    options.add(new Option(coupon, off));
                }
            }
        }
        return options;
    }

    private static long slotOff(Map<Long, UsableCoupon> coupons, Long id, CouponKind kind, long base, long goods,
                                Map<Long, Long> applied) {
        if (id == null) {
            return 0;
        }
        var coupon = coupon(coupons, id, applied);
        if (coupon.kind() != kind) {
            throw refused(coupon.name() + ": " + kind.label() + " 쿠폰이 아닙니다.");
        }
        return take(applied, coupon, coupon.discount().of(base, goods));
    }

    private static UsableCoupon coupon(Map<Long, UsableCoupon> coupons, Long id, Map<Long, Long> applied) {
        var coupon = coupons.get(id);
        if (coupon == null) {
            throw refused("쓸 수 없는 쿠폰입니다. 주문서를 새로 고쳐 주세요.");
        }
        if (applied.containsKey(id)) {
            throw refused(coupon.name() + ": 쿠폰 하나는 한 번만 쓸 수 있습니다.");
        }
        return coupon;
    }

    private static long take(Map<Long, Long> applied, UsableCoupon coupon, long off) {
        if (off <= 0) {
            throw refused(coupon.name() + ": 이 주문에는 쓸 수 없습니다" + (coupon.condition().isEmpty() ? "." : "(" + coupon.condition() + ")."));
        }
        applied.put(coupon.id(), off);
        return off;
    }

    private static BusinessException refused(String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, "coupons", message);
    }
}
