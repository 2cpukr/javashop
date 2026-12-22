package com.javaboard.shop.service;

import com.javaboard.config.StorageTimeZone;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.repository.ShopOrderRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Cancels bank-transfer orders not paid by their deposit time ({@code shop.deposit_days}), every ten minutes, one
 * order per transaction so a busy order does not hold the others.
 */
@Component
public class ShopOrderExpiry {

    private final ShopOrderRepository orders;
    private final ShopOrders shopOrders;

    public ShopOrderExpiry(ShopOrderRepository orders, ShopOrders shopOrders) {
        this.orders = orders;
        this.shopOrders = shopOrders;
    }

    @Scheduled(cron = "${javashop.order.expire-cron:0 */10 * * * *}", zone = "${" + StorageTimeZone.PROPERTY + ":Asia/Seoul}")
    public int cancelUnpaid() {
        var canceled = 0;
        for (var id : orders.findDueIds(OrderStatus.AWAITING_DEPOSIT, Instant.now())) {
            if (shopOrders.expire(id)) {
                canceled++;
            }
        }
        return canceled;
    }
}
