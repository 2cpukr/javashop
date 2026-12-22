package com.javaboard.shop.repository;

import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.domain.ShopOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ShopOrderRepository extends JpaRepository<ShopOrder, Long> {

    List<ShopOrder> findByUserIdOrderByIdDesc(Long userId);

    Optional<ShopOrder> findByIdAndUserId(Long id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrder o where o.id = :id")
    Optional<ShopOrder> lockById(Long id);

    @Query("select o.id from ShopOrder o where o.status = :status and o.depositDueAt < :now order by o.id")
    List<Long> findDueIds(OrderStatus status, Instant now);

    /** Orders for the shop's administrators, newest first: of one status ({@code null} = all), of one depositor name ({@code null} = any). */
    @Query(value = """
            select o from ShopOrder o
            where (:status is null or o.status = :status) and (:depositor is null or o.depositorName = :depositor)
            order by o.id desc""",
            countQuery = """
            select count(o) from ShopOrder o
            where (:status is null or o.status = :status) and (:depositor is null or o.depositorName = :depositor)""")
    Page<ShopOrder> findForAdmin(OrderStatus status, String depositor, Pageable pageable);

    @Query("select o.status, count(o) from ShopOrder o group by o.status")
    List<Object[]> countByStatus();
}
