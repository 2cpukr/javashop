package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface ShopOrderItemRepository extends JpaRepository<ShopOrderItem, Long> {

    List<ShopOrderItem> findByOrderIdOrderById(Long orderId);

    List<ShopOrderItem> findByOrderIdInOrderById(Collection<Long> orderIds);

    /** What the member's unpaid orders hold: order id, product id (null once deleted), quantity of each line. */
    @Query("""
            select o.id, i.productId, i.quantity from ShopOrder o join ShopOrderItem i on i.orderId = o.id
            where o.userId = :userId and o.status = com.javaboard.shop.domain.OrderStatus.AWAITING_DEPOSIT""")
    List<Object[]> findUnpaidLines(Long userId);
}
