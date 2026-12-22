package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopMemberCoupon;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShopMemberCouponRepository extends JpaRepository<ShopMemberCoupon, Long> {

    List<ShopMemberCoupon> findByUserIdOrderByIdDesc(Long userId);

    Optional<ShopMemberCoupon> findByCouponIdAndUserId(Long couponId, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from ShopMemberCoupon m where m.couponId = :couponId and m.userId = :userId")
    Optional<ShopMemberCoupon> lock(Long couponId, Long userId);

    List<ShopMemberCoupon> findByOrderId(Long orderId);

    @Query("select m.couponId from ShopMemberCoupon m where m.userId = :userId and m.couponId in :couponIds")
    List<Long> findTaken(Long userId, Collection<Long> couponIds);

    /** How many members got each coupon and how many used it: coupon id, got, used. */
    @Query("""
            select m.couponId, count(m), sum(case when m.orderId is not null then 1 else 0 end)
            from ShopMemberCoupon m where m.couponId in :couponIds group by m.couponId""")
    List<Object[]> countByCoupon(Collection<Long> couponIds);
}
