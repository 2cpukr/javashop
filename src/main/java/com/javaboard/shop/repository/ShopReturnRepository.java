package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ReturnStatus;
import com.javaboard.shop.domain.ShopReturn;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShopReturnRepository extends JpaRepository<ShopReturn, Long> {

    List<ShopReturn> findByOrderIdOrderById(Long orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ShopReturn r where r.id = :id")
    Optional<ShopReturn> lockById(Long id);

    /** Orders with a request still to handle (the orders list's 반품·교환·취소 요청 tab). */
    @Query("select count(distinct r.orderId) from ShopReturn r where r.status in :open")
    long countOrdersWith(Collection<ReturnStatus> open);
}
