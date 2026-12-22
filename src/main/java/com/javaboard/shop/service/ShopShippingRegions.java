package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.ShopShippingRegion;
import com.javaboard.shop.dto.ExtraShipping;
import com.javaboard.shop.dto.ShippingRegionRequest;
import com.javaboard.shop.repository.ShopShippingRegionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Regions with an extra shipping fee (영카트의 추가 배송비): the shop settings screen adds, changes and deletes them
 * (audited), and an order's postcode finds its fee.
 */
@Service
@Transactional
public class ShopShippingRegions {

    private static final Pattern POSTCODE = Pattern.compile("[0-9]{5}");

    private final ShopShippingRegionRepository regions;
    private final AuditRecorder audit;

    public ShopShippingRegions(ShopShippingRegionRepository regions, AuditRecorder audit) {
        this.regions = regions;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<ShopShippingRegion> list() {
        return regions.findAllByOrderByZipFromAscIdAsc();
    }

    /** The extra fee of a postcode ({@link ExtraShipping#NONE} when it is not a postcode or in no region). */
    @Transactional(readOnly = true)
    public ExtraShipping of(String postcode) {
        var code = postcode == null ? "" : postcode.strip();
        if (!POSTCODE.matcher(code).matches()) {
            return ExtraShipping.NONE;
        }
        return regions.findFirstByZipFromLessThanEqualAndZipToGreaterThanEqualOrderByFeeDescIdAsc(code, code)
                .map(region -> new ExtraShipping(region.getName(), region.getFee())).orElse(ExtraShipping.NONE);
    }

    public Long create(ShippingRegionRequest request) {
        check(request);
        var region = regions.save(new ShopShippingRegion(request.name().strip(), request.zipFrom(), request.zipTo(),
                request.fee()));
        audit.recordAdminAction(ShopAuditAction.SHOP_SHIPPING_REGION_CREATE, String.valueOf(region.getId()));
        return region.getId();
    }

    public void update(Long id, ShippingRegionRequest request) {
        check(request);
        find(id).change(request.name().strip(), request.zipFrom(), request.zipTo(), request.fee());
        audit.recordAdminAction(ShopAuditAction.SHOP_SHIPPING_REGION_UPDATE, String.valueOf(id));
    }

    public void delete(Long id) {
        regions.delete(find(id));
        audit.recordAdminAction(ShopAuditAction.SHOP_SHIPPING_REGION_DELETE, String.valueOf(id));
    }

    private ShopShippingRegion find(Long id) {
        return regions.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "지역을 찾을 수 없습니다."));
    }

    private static void check(ShippingRegionRequest request) {
        if (request.zipFrom().compareTo(request.zipTo()) > 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "zipTo", "끝 우편번호가 시작 우편번호보다 작습니다.");
        }
    }
}
