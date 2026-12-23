package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopReview;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShopReviewRepository extends JpaRepository<ShopReview, Long> {

    Page<ShopReview> findByProductIdAndHiddenFalseOrderByIdDesc(Long productId, Pageable page);

    Page<ShopReview> findByHiddenOrderByIdDesc(boolean hidden, Pageable page);

    /** The product's shown reviews: their count and average stars (null without any). */
    @Query("select count(r), avg(r.rating) from ShopReview r where r.productId = :productId and r.hidden = false")
    List<Object[]> summary(Long productId);

    /** Per product with shown reviews: its id, count and average stars. */
    @Query("""
            select r.productId, count(r), avg(r.rating) from ShopReview r
            where r.productId in :productIds and r.hidden = false group by r.productId""")
    List<Object[]> summaries(Collection<Long> productIds);

    List<ShopReview> findByOrderItemIdIn(Collection<Long> orderItemIds);

    Optional<ShopReview> findByOrderItemId(Long orderItemId);
}
