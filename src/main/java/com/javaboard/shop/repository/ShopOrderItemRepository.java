package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ShopOrderItemRepository extends JpaRepository<ShopOrderItem, Long> {

    List<ShopOrderItem> findByOrderIdOrderById(Long orderId);

    List<ShopOrderItem> findByOrderIdInOrderById(Collection<Long> orderIds);
}
