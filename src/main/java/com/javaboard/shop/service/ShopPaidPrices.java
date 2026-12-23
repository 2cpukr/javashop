package com.javaboard.shop.service;

import com.javaboard.shop.domain.CouponKind;
import com.javaboard.shop.domain.ShopCoupon;
import com.javaboard.shop.domain.ShopMemberCoupon;
import com.javaboard.shop.domain.ShopOrderItem;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.repository.ShopCouponRepository;
import com.javaboard.shop.repository.ShopMemberCouponRepository;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * What the member paid for each product line of an order: its price less its share of the order's coupons, for refunds
 * of a part. A product or category coupon comes off the lines it fits, an order coupon off all of them, each in
 * proportion to what is left; shipping and installation coupons do not touch the products. The lines together are
 * exactly the goods less those coupons, however the member splits a return.
 */
@Component
public class ShopPaidPrices {

    private final ShopOrderItemRepository orderItems;
    private final ShopMemberCouponRepository memberCoupons;
    private final ShopCouponRepository coupons;
    private final ShopProductRepository products;

    public ShopPaidPrices(ShopOrderItemRepository orderItems, ShopMemberCouponRepository memberCoupons,
                          ShopCouponRepository coupons, ShopProductRepository products) {
        this.orderItems = orderItems;
        this.memberCoupons = memberCoupons;
        this.coupons = coupons;
        this.products = products;
    }

    /** Order line id to the won paid for it (installation left out). */
    @Transactional(readOnly = true)
    public Map<Long, Long> of(Long orderId) {
        var items = orderItems.findByOrderIdOrderById(orderId);
        var paid = new LinkedHashMap<Long, Long>();
        items.forEach(item -> paid.put(item.getId(), item.getUnitPrice() * item.getQuantity()));
        var used = memberCoupons.findByOrderId(orderId);
        if (used.isEmpty()) {
            return paid;
        }
        var kinds = coupons.findAllById(used.stream().map(ShopMemberCoupon::getCouponId).toList()).stream()
                .collect(Collectors.toMap(ShopCoupon::getId, Function.identity()));
        // As they were taken off: the lines' coupons first, then the order's.
        for (var perLine : List.of(true, false)) {
            for (var coupon : used) {
                var kind = kinds.get(coupon.getCouponId());
                if (kind == null || kind.getKind() == CouponKind.SHIPPING || kind.getKind() == CouponKind.INSTALL
                        || kind.getKind().perLine() != perLine) {
                    continue;
                }
                var fitting = perLine ? items.stream().filter(fits(kind, items)).map(ShopOrderItem::getId).toList()
                        : List.<Long>of();
                takeOff(paid, fitting.isEmpty() ? List.copyOf(paid.keySet()) : fitting, coupon.getDiscount());
            }
        }
        return paid;
    }

    private Predicate<ShopOrderItem> fits(ShopCoupon coupon, List<ShopOrderItem> items) {
        if (coupon.getKind() == CouponKind.PRODUCT) {
            return item -> coupon.getTargetId().equals(item.getProductId());
        }
        var inCategory = products.findAllById(items.stream().map(ShopOrderItem::getProductId).distinct().toList()).stream()
                .filter(product -> coupon.getTargetId().equals(product.getCategoryId())).map(ShopProduct::getId)
                .collect(Collectors.toSet());
        return item -> inCategory.contains(item.getProductId());
    }

    /** Spreads {@code off} over the lines in proportion to what is left of each, to the last won. */
    static void takeOff(Map<Long, Long> paid, List<Long> lines, long off) {
        var base = lines.stream().mapToLong(paid::get).sum();
        var rest = Math.min(off, base);
        for (var line : lines) {
            if (base <= 0) {
                return;
            }
            var price = paid.get(line);
            // The share of what is still to take, so that rounding never loses or adds a won.
            var share = line.equals(lines.getLast()) ? rest : rest * price / base;
            paid.put(line, price - share);
            rest -= share;
            base -= price;
        }
    }
}
