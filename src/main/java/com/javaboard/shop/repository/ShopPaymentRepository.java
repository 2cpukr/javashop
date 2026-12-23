package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopPayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShopPaymentRepository extends JpaRepository<ShopPayment, Long> {

    Optional<ShopPayment> findByPgOrderId(String pgOrderId);
}
