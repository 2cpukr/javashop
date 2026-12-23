package com.javaboard.shop.service;

import com.javaboard.service.member.MemberDataCleaner;
import com.javaboard.shop.domain.ShopAddress;
import com.javaboard.shop.domain.ShopAuditLog;
import com.javaboard.shop.domain.ShopCartItem;
import com.javaboard.shop.domain.ShopConsent;
import com.javaboard.shop.domain.ShopCoupon;
import com.javaboard.shop.domain.ShopMemberCoupon;
import com.javaboard.shop.domain.ShopOrder;
import com.javaboard.shop.domain.ShopOrderEvent;
import com.javaboard.shop.domain.ShopQuestion;
import com.javaboard.shop.domain.ShopReview;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * When javaboard purges a member for good: their cart, kept address, shop consent, coupons, reviews and questions go (a coupon issued to
 * them alone is deleted too), and so do the refund accounts they gave; their orders stay for the period the law asks orders to be kept, no longer linked to the
 * account.
 */
@Component
public class ShopMemberDataCleaner implements MemberDataCleaner {

    private final EntityManager entityManager;

    public ShopMemberDataCleaner(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public List<Class<?>> entities() {
        return List.of(ShopCartItem.class, ShopAddress.class, ShopConsent.class, ShopMemberCoupon.class,
                ShopCoupon.class, ShopOrder.class, ShopOrderEvent.class, ShopReview.class, ShopQuestion.class,
                ShopAuditLog.class);
    }

    @Override
    public void clean(Long userId) {
        MemberDataCleaner.execute(entityManager, userId,
                "delete from ShopCartItem c where c.userId = :id",
                "delete from ShopAddress a where a.userId = :id",
                "delete from ShopConsent c where c.userId = :id",
                "delete from ShopMemberCoupon c where c.userId = :id",
                "delete from ShopReview r where r.userId = :id",
                "delete from ShopQuestion q where q.userId = :id",
                "delete from ShopRefundAccount a where a.returnId in (select r.id from ShopReturn r"
                        + " where r.orderId in (select o.id from ShopOrder o where o.userId = :id))",
                // The log stays, under the former member's alias (set before the cleaners run) and no longer where from.
                "update ShopAuditLog l set l.username = (select u.username from User u where u.id = :id),"
                        + " l.ipAddress = null, l.userAgent = null where l.userId = :id",
                "update ShopOrder o set o.userId = null where o.userId = :id",
                "update ShopOrderEvent e set e.actorId = null where e.actorId = :id");
        // A coupon issued to them alone: deleted, and no longer pointing at the account (a coupon without a member
        // would otherwise be one for every member, so it is deleted first).
        entityManager.createQuery("update ShopCoupon c set c.deletedAt = :now, c.userId = null where c.userId = :id")
                .setParameter("now", Instant.now()).setParameter("id", userId).executeUpdate();
    }
}
