package com.javaboard.shop.service;

import com.javaboard.service.member.MemberDataCleaner;
import com.javaboard.shop.domain.ShopAddress;
import com.javaboard.shop.domain.ShopCartItem;
import com.javaboard.shop.domain.ShopConsent;
import com.javaboard.shop.domain.ShopOrder;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * When javaboard purges a member for good: their cart, kept address and shop consent go; their orders stay for the
 * period the law asks orders to be kept, no longer linked to the account.
 */
@Component
public class ShopMemberDataCleaner implements MemberDataCleaner {

    private final EntityManager entityManager;

    public ShopMemberDataCleaner(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public List<Class<?>> entities() {
        return List.of(ShopCartItem.class, ShopAddress.class, ShopConsent.class, ShopOrder.class);
    }

    @Override
    public void clean(Long userId) {
        MemberDataCleaner.execute(entityManager, userId,
                "delete from ShopCartItem c where c.userId = :id",
                "delete from ShopAddress a where a.userId = :id",
                "delete from ShopConsent c where c.userId = :id",
                "update ShopOrder o set o.userId = null where o.userId = :id");
    }
}
