package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopRefundAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;

public interface ShopRefundAccountRepository extends JpaRepository<ShopRefundAccount, Long> {

    @Modifying
    @Query("delete from ShopRefundAccount a where a.deleteAfter < :now")
    int deleteExpired(Instant now);
}
