package com.javaboard.shop.service;

import com.javaboard.shop.dto.Delivery;
import com.javaboard.shop.dto.OrderTracking;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.repository.ShopShipmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** How a member's own order is being sent (parcels, installation visit, what is left) and its history, for the web and the app. */
@Service
@Transactional(readOnly = true)
public class ShopOrderTracking {

    private final ShopOrderRepository orders;
    private final ShopOrderItemRepository orderItems;
    private final ShopShipmentRepository shipments;
    private final ShopOrderEvents events;

    public ShopOrderTracking(ShopOrderRepository orders, ShopOrderItemRepository orderItems,
                             ShopShipmentRepository shipments, ShopOrderEvents events) {
        this.orders = orders;
        this.orderItems = orderItems;
        this.shipments = shipments;
        this.events = events;
    }

    /** Empty unless it is the member's order. */
    public Optional<OrderTracking> of(Long userId, Long orderId) {
        return orders.findByIdAndUserId(orderId, userId).map(order -> new OrderTracking(order.getStatus(), order.card(),
                Delivery.of(order, orderItems.findByOrderIdOrderById(orderId), shipments.findByOrderIdOrderById(orderId)),
                events.forMember(orderId)));
    }
}
