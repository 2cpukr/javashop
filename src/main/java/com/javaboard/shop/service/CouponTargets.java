package com.javaboard.shop.service;

import com.javaboard.shop.domain.CouponKind;
import com.javaboard.shop.domain.ShopCoupon;
import com.javaboard.shop.dto.CategoryItem;
import com.javaboard.shop.dto.UsableCoupon;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** The names of the products and categories coupons take money off (two queries for any number of coupons). */
@Component
public class CouponTargets {

    private final ShopProductRepository products;
    private final ShopCategoryRepository categories;

    public CouponTargets(ShopProductRepository products, ShopCategoryRepository categories) {
        this.products = products;
        this.categories = categories;
    }

    /** Coupon id to the name of its product or category (coupons of other kinds are left out). */
    @Transactional(readOnly = true)
    public Map<Long, String> names(Collection<ShopCoupon> coupons) {
        var productIds = coupons.stream().filter(c -> c.getKind() == CouponKind.PRODUCT).map(ShopCoupon::getTargetId).toList();
        var productNames = productIds.isEmpty() ? Map.<Long, String>of() : byId(products.findNames(productIds));
        var categoryNames = coupons.stream().anyMatch(c -> c.getKind() == CouponKind.CATEGORY)
                ? byId(categories.findItems()) : Map.<Long, String>of();
        var names = new HashMap<Long, String>();
        for (var coupon : coupons) {
            var name = switch (coupon.getKind()) {
                case PRODUCT -> productNames.get(coupon.getTargetId());
                case CATEGORY -> categoryNames.get(coupon.getTargetId());
                default -> null;
            };
            if (name != null) {
                names.put(coupon.getId(), name);
            }
        }
        return names;
    }

    @Transactional(readOnly = true)
    public boolean productExists(Long id) {
        return products.existsById(id);
    }

    @Transactional(readOnly = true)
    public boolean categoryExists(Long id) {
        return categories.existsById(id);
    }

    /** The products and categories the coupon dialog offers. */
    @Transactional(readOnly = true)
    public List<CategoryItem> productChoices() {
        return products.findNames();
    }

    @Transactional(readOnly = true)
    public List<CategoryItem> categoryChoices() {
        return categories.findItems();
    }

    /** The coupons as members use them, each with its last day. */
    public List<UsableCoupon> usable(Collection<ShopCoupon> coupons, Function<ShopCoupon, LocalDate> endsOn) {
        var names = names(coupons);
        return coupons.stream().map(coupon -> new UsableCoupon(coupon.getId(), coupon.getName(), coupon.getKind(),
                        coupon.getTargetId(), names.get(coupon.getId()), coupon.discount(), endsOn.apply(coupon)))
                .sorted(java.util.Comparator.comparing(UsableCoupon::endsOn).thenComparing(UsableCoupon::id))
                .toList();
    }

    private static Map<Long, String> byId(List<CategoryItem> items) {
        var map = new HashMap<Long, String>();
        items.forEach(item -> map.put(item.id(), item.name()));
        return map;
    }
}
