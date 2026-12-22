package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopCarrier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ShopCarrierRepository extends JpaRepository<ShopCarrier, Long> {

    List<ShopCarrier> findAllByOrderBySortOrderAscIdAsc();

    @Query("select coalesce(max(c.sortOrder), 0) from ShopCarrier c")
    int maxSortOrder();
}
