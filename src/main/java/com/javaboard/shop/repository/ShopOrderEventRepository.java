package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopOrderEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShopOrderEventRepository extends JpaRepository<ShopOrderEvent, Long> {

    List<ShopOrderEvent> findByOrderIdOrderById(Long orderId);
}
