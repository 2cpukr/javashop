package com.javaboard.shop.service;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** A coupon's share of each order line: in proportion, to the last won, never more than the line. */
class ShopPaidPricesTest {

    @Test
    void theSharesAddUpToTheCouponExactly() {
        var paid = prices(10_000, 10_000, 10_000);
        ShopPaidPrices.takeOff(paid, List.of(1L, 2L, 3L), 1_000);
        assertThat(paid.values().stream().mapToLong(Long::longValue).sum()).isEqualTo(29_000);
        assertThat(paid.values()).allMatch(won -> won == 9_666 || won == 9_667);
    }

    @Test
    void onlyTheLinesItFitsPayForItAndNoneGoesBelowZero() {
        var paid = prices(5_000, 90_000, 0);
        ShopPaidPrices.takeOff(paid, List.of(1L), 8_000);
        assertThat(paid.values()).containsExactly(0L, 90_000L, 0L);
        ShopPaidPrices.takeOff(paid, List.of(1L, 2L, 3L), 1_000);
        assertThat(paid.values()).containsExactly(0L, 89_000L, 0L);
        ShopPaidPrices.takeOff(paid, List.of(1L, 3L), 1_000);
        assertThat(paid.values()).containsExactly(0L, 89_000L, 0L);
    }

    private static Map<Long, Long> prices(long... won) {
        var paid = new LinkedHashMap<Long, Long>();
        for (var price : won) {
            paid.put(paid.size() + 1L, price);
        }
        return paid;
    }
}
