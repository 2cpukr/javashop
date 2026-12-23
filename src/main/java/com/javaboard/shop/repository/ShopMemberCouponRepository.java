package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopMemberCoupon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShopMemberCouponRepository extends JpaRepository<ShopMemberCoupon, Long> {

    List<ShopMemberCoupon> findByUserIdOrderByIdDesc(Long userId);

    Optional<ShopMemberCoupon> findByCouponIdAndUserId(Long couponId, Long userId);

    /**
     * Marks the member's coupon used on the order if it is unused and in its dates; 0 rows otherwise. The database
     * decides, so of orders placed at the same moment only one gets it.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update ShopMemberCoupon m set m.orderId = :orderId, m.discount = :discount
            where m.couponId = :couponId and m.userId = :userId and m.orderId is null
                and m.startsOn <= :today and m.endsOn >= :today""")
    int useOnce(Long couponId, Long userId, Long orderId, long discount, LocalDate today);

    List<ShopMemberCoupon> findByOrderId(Long orderId);

    @Query("select m.couponId from ShopMemberCoupon m where m.userId = :userId and m.couponId in :couponIds")
    List<Long> findTaken(Long userId, Collection<Long> couponIds);

    /** How many members got each coupon and how many used it: coupon id, got, used. */
    @Query("""
            select m.couponId, count(m), sum(case when m.orderId is not null then 1 else 0 end)
            from ShopMemberCoupon m where m.couponId in :couponIds group by m.couponId""")
    List<Object[]> countByCoupon(Collection<Long> couponIds);
}
