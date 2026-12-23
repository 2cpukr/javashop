package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopConsent;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface ShopConsentRepository extends JpaRepository<ShopConsent, Long> {

    /** Holds the member's row until the transaction ends, so that their orders are placed one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ShopConsent c where c.userId = :userId")
    Optional<ShopConsent> lock(Long userId);
}
