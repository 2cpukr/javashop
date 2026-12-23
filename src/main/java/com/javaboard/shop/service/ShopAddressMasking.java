package com.javaboard.shop.service;

import com.javaboard.config.StorageTimeZone;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Masks the recipients of orders past the 받는 분 정보 보관 days, every night, one order per transaction. */
@Component
public class ShopAddressMasking {

    private final ShopAddressRetention retention;

    public ShopAddressMasking(ShopAddressRetention retention) {
        this.retention = retention;
    }

    @Scheduled(cron = "${javashop.order.mask-cron:0 40 4 * * *}", zone = "${" + StorageTimeZone.PROPERTY + ":Asia/Seoul}")
    public int maskDue() {
        var masked = 0;
        for (var id : retention.due()) {
            if (retention.mask(id)) {
                masked++;
            }
        }
        return masked;
    }
}
