package com.javaboard.shop.controller.admin;

import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.dto.ShipmentRequest;
import com.javaboard.shop.dto.VisitRequest;
import com.javaboard.shop.service.ShopShipments;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Sending an order from its dialog (배송 추적): parcels, delivered, the installation visit and installed. All audited. */
@AdminMenu(ShopAdminMenus.ORDERS)
@RestController
@RequestMapping("/api/admin/shop/orders/{id}")
public class ShopShipmentAdminApi {

    private final ShopShipments shipments;

    public ShopShipmentAdminApi(ShopShipments shipments) {
        this.shipments = shipments;
    }

    @PostMapping("/shipments")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Long> add(@PathVariable Long id, @Valid @RequestBody ShipmentRequest body) {
        return Map.of("id", shipments.add(id, body));
    }

    @PutMapping("/shipments/{shipmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void change(@PathVariable Long id, @PathVariable Long shipmentId, @Valid @RequestBody ShipmentRequest body) {
        shipments.change(id, shipmentId, body);
    }

    @PostMapping("/shipments/{shipmentId}/delivered")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delivered(@PathVariable Long id, @PathVariable Long shipmentId) {
        shipments.delivered(id, shipmentId);
    }

    @PutMapping("/visit")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void visit(@PathVariable Long id, @Valid @RequestBody VisitRequest body) {
        shipments.visit(id, body);
    }

    @PostMapping("/installed")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void installed(@PathVariable Long id) {
        shipments.installed(id);
    }
}
