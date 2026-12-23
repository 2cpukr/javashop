package com.javaboard.shop.service;

import com.javaboard.config.StorageTimeZone;
import com.javaboard.shop.repository.ShopRefundAccountRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Deletes refund accounts whose keeping ended (30 days after the refund or the refusal), every night. */
@Service
public class ShopRefundAccountExpiry {

    private final ShopRefundAccountRepository accounts;

    public ShopRefundAccountExpiry(ShopRefundAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Scheduled(cron = "${javashop.refund-account.expire-cron:0 30 3 * * *}", zone = "${" + StorageTimeZone.PROPERTY + ":Asia/Seoul}")
    @Transactional
    public int deleteExpired() {
        return accounts.deleteExpired(Instant.now());
    }
}
