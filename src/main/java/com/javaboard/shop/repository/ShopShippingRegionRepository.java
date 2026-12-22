package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopShippingRegion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ShopShippingRegionRepository extends JpaRepository<ShopShippingRegion, Long> {

    List<ShopShippingRegion> findAllByOrderByZipFromAscIdAsc();

    /** The region a postcode is in; where ranges overlap, the larger fee. */
    Optional<ShopShippingRegion> findFirstByZipFromLessThanEqualAndZipToGreaterThanEqualOrderByFeeDescIdAsc(
            String postcode, String samePostcode);
}
