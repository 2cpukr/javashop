package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopShipment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShopShipmentRepository extends JpaRepository<ShopShipment, Long> {

    List<ShopShipment> findByOrderIdOrderById(Long orderId);

    List<ShopShipment> findByOrderIdInOrderById(Collection<Long> orderIds);

    Optional<ShopShipment> findByIdAndOrderId(Long id, Long orderId);

    long countByOrderId(Long orderId);
}
