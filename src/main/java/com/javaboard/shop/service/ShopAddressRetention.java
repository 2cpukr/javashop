package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.OrderEventKind;
import com.javaboard.shop.domain.ReturnStatus;
import com.javaboard.shop.dto.AddressKeepRequest;
import com.javaboard.shop.repository.ShopOrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * 받는 분 정보 보관: a finished order (완료 or 취소, with no 반품·교환·취소 still open) keeps its recipient for
 * {@code shop.address_keep_days} days (default 90, longer than the 반품 days), then the names (recipient, depositor) are
 * masked and the phone, address, installation request and 현금영수증 number are cleared for good (a number not issued
 * yet, once it is). The order's amounts and products stay until {@link ShopOrderDeletion}. The
 * address a member saved for their next order (shop_addresses) is theirs and is not touched.
 */
@Service
@Transactional
public class ShopAddressRetention {

    public static final String KEEP_DAYS = "shop.address_keep_days";
    public static final int DEFAULT_KEEP_DAYS = 90;

    private final ShopOrderRepository orders;
    private final ShopSettings settings;
    private final ShopReturnPolicy returns;
    private final OrderSupport support;

    public ShopAddressRetention(ShopOrderRepository orders, ShopSettings settings, ShopReturnPolicy returns,
                                OrderSupport support) {
        this.orders = orders;
        this.settings = settings;
        this.returns = returns;
        this.support = support;
    }

    @Transactional(readOnly = true)
    public int keepDays() {
        var days = settings.getInt(KEEP_DAYS, DEFAULT_KEEP_DAYS);
        return days < 30 || days > 1825 ? DEFAULT_KEEP_DAYS : days;
    }

    public void save(AddressKeepRequest request) {
        if (request.days() <= returns.current().days()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "days",
                    "보관 기간은 반품 신청 기간(" + returns.current().days() + "일)보다 길어야 합니다.");
        }
        if (request.days() != keepDays()) {
            settings.set(KEEP_DAYS, String.valueOf(request.days()));
            support.audit().recordAdminAction(ShopAuditAction.SHOP_SETTINGS_UPDATE, KEEP_DAYS);
        }
    }

    /** The orders whose recipient is due to be masked now. */
    @Transactional(readOnly = true)
    public List<Long> due() {
        return orders.findToMask(Instant.now().minus(Duration.ofDays(keepDays())), ReturnStatus.OPEN);
    }

    /** Masks one order's recipient (its own transaction); false when it was masked already. */
    public boolean mask(Long orderId) {
        var order = orders.lockById(orderId).orElse(null);
        if (order == null || !order.maskRecipient()) {
            return false;
        }
        support.events().bySystem(orderId, OrderEventKind.MASKED, null);
        support.audit().recordSystemAction(ShopAuditAction.SHOP_ORDER_MASK, String.valueOf(orderId), "reason=keep_days");
        return true;
    }
}
