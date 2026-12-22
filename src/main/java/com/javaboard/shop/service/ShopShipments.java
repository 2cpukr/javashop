package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.OrderEventKind;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.domain.ShopOrder;
import com.javaboard.shop.domain.ShopOrderItem;
import com.javaboard.shop.domain.ShopShipment;
import com.javaboard.shop.dto.OrderView;
import com.javaboard.shop.dto.ShipmentRequest;
import com.javaboard.shop.dto.VisitRequest;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.repository.ShopShipmentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * Sending an order (배송 추적): parcels with a carrier, an invoice and the products in them, the installation visit, and
 * when each is done. The first one moves a paid order to 배송·설치. Each change is audited (order number only) and
 * written in the order's history.
 */
@Service
@Transactional
public class ShopShipments {

    private final ShopOrderRepository orders;
    private final ShopOrderItemRepository orderItems;
    private final ShopShipmentRepository shipments;
    private final ShopCarriers carriers;
    private final ShopOrderEvents events;
    private final AuditRecorder audit;

    public ShopShipments(ShopOrderRepository orders, ShopOrderItemRepository orderItems, ShopShipmentRepository shipments,
                         ShopCarriers carriers, ShopOrderEvents events, AuditRecorder audit) {
        this.orders = orders;
        this.orderItems = orderItems;
        this.shipments = shipments;
        this.carriers = carriers;
        this.events = events;
        this.audit = audit;
    }

    /** Sends some of the order's unsent products in a parcel. */
    public Long add(Long orderId, ShipmentRequest request) {
        var order = deliverable(orderId);
        var carrier = carriers.find(request.carrierId());
        var items = chosen(orderId, request.itemIds(), null);
        var shipment = shipments.save(new ShopShipment(orderId, carrier, request.invoice().strip()));
        items.forEach(item -> item.sendIn(shipment.getId()));
        events.byAdmin(orderId, OrderEventKind.SHIPMENT, OrderEventKind.join(shipment.label(), OrderView.titleOf(items)));
        started(order);
        audit.recordAdminAction(ShopAuditAction.SHOP_SHIPMENT_CREATE, String.valueOf(orderId), "shipment=" + shipment.getId());
        return shipment.getId();
    }

    /** Changes a parcel's carrier, invoice and products (a product may move back to unsent). */
    public void change(Long orderId, Long shipmentId, ShipmentRequest request) {
        deliverable(orderId);
        var shipment = find(orderId, shipmentId);
        var items = chosen(orderId, request.itemIds(), shipmentId);
        orderItems.findByOrderIdOrderById(orderId).stream().filter(item -> shipmentId.equals(item.getShipmentId()))
                .forEach(item -> item.sendIn(null));
        items.forEach(item -> item.sendIn(shipmentId));
        shipment.change(carriers.find(request.carrierId()), request.invoice().strip());
        events.byAdmin(orderId, OrderEventKind.SHIPMENT_CHANGE, OrderEventKind.join(shipment.label(), OrderView.titleOf(items)));
        audit.recordAdminAction(ShopAuditAction.SHOP_SHIPMENT_UPDATE, String.valueOf(orderId), "shipment=" + shipmentId);
    }

    public void delivered(Long orderId, Long shipmentId) {
        deliverable(orderId);
        var shipment = find(orderId, shipmentId);
        if (shipment.getDeliveredAt() != null) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 배송 완료로 바꾼 발송입니다.");
        }
        shipment.markDelivered();
        events.byAdmin(orderId, OrderEventKind.DELIVERED, shipment.label());
        audit.recordAdminAction(ShopAuditAction.SHOP_SHIPMENT_DELIVERED, String.valueOf(orderId), "shipment=" + shipmentId);
    }

    /** Sets (or moves) the installation visit. */
    public void visit(Long orderId, VisitRequest request) {
        var order = deliverable(orderId);
        if (!order.hasInstallation()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "설치가 없는 주문입니다.");
        }
        var time = text(request.time());
        var technician = text(request.technician());
        order.scheduleVisit(request.day(), time, technician);
        events.byAdmin(orderId, OrderEventKind.VISIT, OrderEventKind.join(request.day().toString(),
                Objects.toString(time, ""), Objects.toString(technician, "")));
        started(order);
        audit.recordAdminAction(ShopAuditAction.SHOP_INSTALL_VISIT, String.valueOf(orderId));
    }

    public void installed(Long orderId) {
        var order = deliverable(orderId);
        if (order.getVisitDate() == null) {
            throw new BusinessException(HttpStatus.CONFLICT, "설치 일정을 먼저 정해 주세요.");
        }
        if (order.getInstalledAt() != null) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 설치 완료로 바꾼 주문입니다.");
        }
        order.markInstalled();
        events.byAdmin(orderId, OrderEventKind.INSTALLED, null);
        audit.recordAdminAction(ShopAuditAction.SHOP_INSTALL_DONE, String.valueOf(orderId));
    }

    private ShopOrder deliverable(Long orderId) {
        var order = orders.lockById(orderId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다."));
        if (!order.deliverable()) {
            throw new BusinessException(HttpStatus.CONFLICT, "지금 상태(" + order.getStatus().label()
                    + ")에서는 보낼 수 없습니다. 입금 확인 뒤, 완료 전에만 됩니다.");
        }
        return order;
    }

    private void started(ShopOrder order) {
        if (order.startDelivery()) {
            events.bySystem(order.getId(), OrderEventKind.STATUS, OrderStatus.SHIPPING.name());
        }
    }

    private ShopShipment find(Long orderId, Long shipmentId) {
        return shipments.findByIdAndOrderId(shipmentId, orderId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "발송을 찾을 수 없습니다."));
    }

    /** The chosen products of the order that are not installed and unsent (or already in {@code shipmentId}). */
    private List<ShopOrderItem> chosen(Long orderId, List<Long> itemIds, Long shipmentId) {
        var ids = new HashSet<>(itemIds == null ? List.<Long>of() : itemIds);
        var items = orderItems.findByOrderIdOrderById(orderId).stream().filter(item -> ids.contains(item.getId())).toList();
        if (items.isEmpty() || items.size() != ids.size()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "itemIds", "이 송장으로 보내는 상품을 골라 주세요.");
        }
        for (var item : items) {
            if (item.isInstall() || (item.getShipmentId() != null && !item.getShipmentId().equals(shipmentId))) {
                throw new BusinessException(HttpStatus.CONFLICT, "itemIds",
                        item.getProductName() + ": 설치 상품이거나 이미 보낸 상품입니다. 화면을 새로 고쳐 주세요.");
            }
        }
        return items;
    }

    private static String text(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
