package com.javaboard.shop.service;

import com.javaboard.config.StorageTimeZone;
import com.javaboard.repository.common.NewTransaction;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.ReturnStatus;
import com.javaboard.shop.repository.ShopOrderRepository;
import jakarta.persistence.EntityManager;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.List;

/**
 * Deletes orders {@value #KEEP_YEARS} years after they finished (완료 or 취소, with no 반품·교환·취소 still open), every
 * night, one order per transaction, with all that hangs on them: products, parcels, history, returns, payment and the
 * coupons used on them. The law asks for 5 years. A member's review stays, without its link to the order.
 */
@Component
public class ShopOrderDeletion {

    public static final int KEEP_YEARS = 7;

    /** In this order, as they refer to one another. */
    private static final List<String> STEPS = List.of(
            "update ShopReview v set v.orderItemId = null where v.orderItemId in (select i.id from ShopOrderItem i where i.orderId = :id)",
            "delete from ShopReturnItem x where x.returnId in (select r.id from ShopReturn r where r.orderId = :id)",
            "delete from ShopRefundAccount a where a.returnId in (select r.id from ShopReturn r where r.orderId = :id)",
            "delete from ShopReturn r where r.orderId = :id",
            "delete from ShopPayment p where p.orderId = :id",
            "delete from ShopOrderItem i where i.orderId = :id",
            "delete from ShopShipment s where s.orderId = :id",
            "delete from ShopOrderEvent e where e.orderId = :id",
            "delete from ShopMemberCoupon m where m.orderId = :id",
            "delete from ShopOrder o where o.id = :id");

    private final ShopOrderRepository orders;
    private final EntityManager entityManager;
    private final NewTransaction transaction;
    private final ShopAudit audit;
    private final StorageTimeZone storageTimeZone;

    public ShopOrderDeletion(ShopOrderRepository orders, EntityManager entityManager, NewTransaction transaction,
                             ShopAudit audit, StorageTimeZone storageTimeZone) {
        this.orders = orders;
        this.entityManager = entityManager;
        this.transaction = transaction;
        this.audit = audit;
        this.storageTimeZone = storageTimeZone;
    }

    @Scheduled(cron = "${javashop.order.delete-cron:0 0 5 * * *}", zone = "${" + StorageTimeZone.PROPERTY + ":Asia/Seoul}")
    public int deleteExpired() {
        var before = ZonedDateTime.ofInstant(Instant.now(), storageTimeZone.zone()).minusYears(KEEP_YEARS).toInstant();
        var due = orders.findToDelete(before, ReturnStatus.OPEN);
        due.forEach(id -> transaction.run(() -> delete(id)));
        return due.size();
    }

    private void delete(Long orderId) {
        for (var step : STEPS) {
            entityManager.createQuery(step).setParameter("id", orderId).executeUpdate();
        }
        audit.recordSystemAction(ShopAuditAction.SHOP_ORDER_DELETE, String.valueOf(orderId), null);
    }
}
