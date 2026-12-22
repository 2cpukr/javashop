package com.javaboard.shop.repository;

import com.javaboard.shop.domain.CouponSource;
import com.javaboard.shop.domain.ShopCoupon;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShopCouponRepository extends JpaRepository<ShopCoupon, Long> {

    /** The administrators' list of the given sources, newest first, of a name containing {@code q} ({@code null}: any). */
    @Query(value = """
            select c from ShopCoupon c where c.source in :sources and c.deletedAt is null
              and (:q is null or c.name like concat('%', :q, '%') or c.userId = :userId)
            order by c.id desc""",
            countQuery = """
            select count(c) from ShopCoupon c where c.source in :sources and c.deletedAt is null
              and (:q is null or c.name like concat('%', :q, '%') or c.userId = :userId)""")
    Page<ShopCoupon> findForAdmin(Collection<CouponSource> sources, String q, Long userId, Pageable pageable);

    Optional<ShopCoupon> findByIdAndDeletedAtIsNull(Long id);

    /** Coupons issued to every member that are open on the day. */
    @Query("""
            select c from ShopCoupon c where c.source = com.javaboard.shop.domain.CouponSource.ISSUE
              and c.userId is null and c.deletedAt is null and c.startsOn <= :day and c.endsOn >= :day""")
    List<ShopCoupon> findOpenForEveryone(LocalDate day);

    /** The coupon zone: coupons members can take on the day, newest first. */
    @Query("""
            select c from ShopCoupon c where c.source = com.javaboard.shop.domain.CouponSource.ZONE
              and c.deletedAt is null and c.startsOn <= :day and c.endsOn >= :day order by c.id desc""")
    List<ShopCoupon> findZone(LocalDate day);

    @Query("select c from ShopCoupon c where c.id in :ids and c.deletedAt is null")
    List<ShopCoupon> findLive(Collection<Long> ids);
}
