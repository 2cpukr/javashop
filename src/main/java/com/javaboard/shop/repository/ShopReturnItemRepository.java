package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopReturnItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ShopReturnItemRepository extends JpaRepository<ShopReturnItem, Long> {

    List<ShopReturnItem> findByReturnIdIn(Collection<Long> returnIds);
}
