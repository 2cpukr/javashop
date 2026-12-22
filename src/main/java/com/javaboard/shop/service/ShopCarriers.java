package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.ShopCarrier;
import com.javaboard.shop.dto.CarrierRequest;
import com.javaboard.shop.repository.ShopCarrierRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * The carriers the order dialog offers (택배사, shop settings): added, changed, moved and deleted, each audited. A
 * shipment keeps the carrier's name and address as they were, so deleting one changes no sent parcel.
 */
@Service
@Transactional
public class ShopCarriers {

    private final ShopCarrierRepository carriers;
    private final AuditRecorder audit;

    public ShopCarriers(ShopCarrierRepository carriers, AuditRecorder audit) {
        this.carriers = carriers;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<ShopCarrier> list() {
        return carriers.findAllByOrderBySortOrderAscIdAsc();
    }

    public Long create(CarrierRequest request) {
        var carrier = carriers.save(new ShopCarrier(request.name().strip(), trackingUrl(request), carriers.maxSortOrder() + 1));
        audit.recordAdminAction(ShopAuditAction.SHOP_CARRIER_CREATE, String.valueOf(carrier.getId()));
        return carrier.getId();
    }

    public void update(Long id, CarrierRequest request) {
        find(id).change(request.name().strip(), trackingUrl(request));
        audit.recordAdminAction(ShopAuditAction.SHOP_CARRIER_UPDATE, String.valueOf(id));
    }

    public void move(Long id, boolean up) {
        find(id);
        if (Reorder.move(list(), id, up, ShopCarrier::getId, ShopCarrier::place)) {
            audit.recordAdminAction(ShopAuditAction.SHOP_CARRIER_PLACE, String.valueOf(id), up ? "up" : "down");
        }
    }

    public void delete(Long id) {
        carriers.delete(find(id));
        audit.recordAdminAction(ShopAuditAction.SHOP_CARRIER_DELETE, String.valueOf(id));
    }

    ShopCarrier find(Long id) {
        return carriers.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "carrierId", "택배사를 찾을 수 없습니다."));
    }

    /** An https address with {송장}, or null for none. */
    private static String trackingUrl(CarrierRequest request) {
        var url = request.trackingUrl() == null ? "" : request.trackingUrl().strip();
        if (url.isEmpty()) {
            return null;
        }
        if (!url.startsWith("https://") || !url.contains(ShopCarrier.INVOICE)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "trackingUrl",
                    "조회 주소는 https://로 시작하고 " + ShopCarrier.INVOICE + " 자리가 있어야 합니다.");
        }
        return url;
    }
}
