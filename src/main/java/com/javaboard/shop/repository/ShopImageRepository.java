package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface ShopImageRepository extends JpaRepository<ShopImage, Long> {

    List<ShopImage> findByProductId(Long productId);

    /** A product's photos in order (the first one is its cover). */
    List<ShopImage> findByProductIdAndPhotoTrueOrderBySortOrderAscIdAsc(Long productId);

    /** Of these images, the ones still loose or already the product's (others belong to another product). */
    @Query("select i from ShopImage i where i.id in :ids and i.couponId is null and (i.productId is null or i.productId = :productId)")
    List<ShopImage> findUsable(Collection<Long> ids, Long productId);

    @Query("select i from ShopImage i where i.productId is null and i.couponId is null and i.createdAt < :before")
    List<ShopImage> findLooseBefore(Instant before);

    @Query("select i from ShopImage i where i.id = :id and i.productId is null and i.couponId is null")
    java.util.Optional<ShopImage> findLoose(Long id);

    List<ShopImage> findByCouponId(Long couponId);
}
