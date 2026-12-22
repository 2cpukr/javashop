package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.domain.CouponDiscount;
import com.javaboard.shop.domain.CouponKind;
import com.javaboard.shop.dto.CartLine;
import com.javaboard.shop.dto.CartTotals;
import com.javaboard.shop.dto.CouponChoice;
import com.javaboard.shop.dto.ExtraShipping;
import com.javaboard.shop.dto.UsableCoupon;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** What coupons take off an order, with free shipping and a region's extra fee. */
class CouponPricingTest {

    private static final LocalDate END = LocalDate.of(2030, 1, 1);

    // A 120,000원 server with 30,000원 installation, and two 50,000원 disks; each product ships for 3,000원.
    private final List<CartLine> lines = List.of(
            new CartLine(1L, 10L, 100L, "서버", 120_000, true, 30_000, 1, 3_000, 5, true, null),
            new CartLine(2L, 20L, 200L, "디스크", 50_000, false, 0, 2, 3_000, 5, true, null));

    private final UsableCoupon server = coupon(1, CouponKind.PRODUCT, 10L, new CouponDiscount(true, 15, 10_000L, 1000, null));
    private final UsableCoupon disks = coupon(2, CouponKind.CATEGORY, 200L, new CouponDiscount(true, 7, null, 100, null));
    private final UsableCoupon bigOrder = coupon(3, CouponKind.ORDER, null, new CouponDiscount(false, 20_000, null, 1, 300_000L));
    private final UsableCoupon order = coupon(4, CouponKind.ORDER, null, new CouponDiscount(true, 10, null, 1000, null));
    private final UsableCoupon shipping = coupon(5, CouponKind.SHIPPING, null, new CouponDiscount(false, 5_000, null, 1, null));
    private final UsableCoupon install = coupon(6, CouponKind.INSTALL, null, new CouponDiscount(false, 50_000, null, 1, null));
    private final List<UsableCoupon> usable = List.of(server, disks, bigOrder, order, shipping, install);

    @Test
    void eachSlotTakesItsCouponRoundedCappedAndNeverMoreThanItsBase() {
        var totals = CartTotals.of(lines, 0);
        var priced = CouponPricing.price(lines, totals, usable,
                new CouponChoice(Map.of(1L, 1L, 2L, 2L), 4L, 5L, 6L));
        // 15% of 120,000 is 18,000, capped at 10,000; 7% of 100,000; 10% of what the lines left (203,000) in thousands;
        // 5,000 off 6,000 shipping; 50,000 off 30,000 installation is 30,000.
        assertThat(priced.applied()).containsExactlyInAnyOrderEntriesOf(
                Map.of(1L, 10_000L, 2L, 7_000L, 4L, 20_000L, 5L, 5_000L, 6L, 30_000L));
        assertThat(priced.totals().discount()).isEqualTo(72_000);
        assertThat(priced.totals().total()).isEqualTo(220_000 + 30_000 + 6_000 - 72_000);
    }

    @Test
    void aCouponThatDoesNotFitIsRefusedWithWhy() {
        var totals = CartTotals.of(lines, 0);
        assertThatThrownBy(() -> CouponPricing.price(lines, totals, usable, new CouponChoice(Map.of(), 3L, null, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("300,000원 이상 주문");
        assertThatThrownBy(() -> CouponPricing.price(lines, totals, usable, new CouponChoice(Map.of(2L, 1L), null, null, null)))
                .hasMessageContaining("이 상품에는 쓸 수 없는 쿠폰");
        assertThatThrownBy(() -> CouponPricing.price(lines, totals, usable, new CouponChoice(Map.of(), 5L, null, null)))
                .hasMessageContaining("주문 금액 할인 쿠폰이 아닙니다");
        assertThatThrownBy(() -> CouponPricing.price(lines, totals, usable, new CouponChoice(Map.of(2L, 2L), 2L, null, null)))
                .hasMessageContaining("한 번만");
        assertThatThrownBy(() -> CouponPricing.price(lines, totals, List.of(), new CouponChoice(Map.of(), 4L, null, null)))
                .hasMessageContaining("쓸 수 없는 쿠폰");
    }

    @Test
    void freeShippingCountsTheGoodsAndTheRegionsFeeIsChargedAnyway() {
        var under = CartTotals.of(lines, 300_000);
        assertThat(under.freeShipping()).isFalse();
        assertThat(under.freeShippingLeft()).isEqualTo(80_000);

        var free = CartTotals.of(lines, 200_000).withExtra(new ExtraShipping("제주", 3_000));
        assertThat(free.freeShipping()).isTrue();
        assertThat(free.shipping()).isZero();
        assertThat(free.total()).isEqualTo(220_000 + 30_000 + 3_000);
        // Nothing left for a shipping coupon to take off (it never takes off the region's fee).
        assertThat(CouponPricing.options(lines, free, usable).shipping()).isEmpty();
        assertThat(CouponPricing.options(lines, CartTotals.of(lines, 0), usable).shipping())
                .extracting(option -> option.discount()).containsExactly(5_000L);
    }

    private static UsableCoupon coupon(long id, CouponKind kind, Long targetId, CouponDiscount discount) {
        return new UsableCoupon(id, "쿠폰" + id, kind, targetId, null, discount, END);
    }
}
