package com.javaboard.shop.service;

import com.javaboard.service.member.idle.IdleMemberKeeper;
import com.javaboard.shop.domain.ReturnStatus;
import com.javaboard.shop.repository.ShopOrderRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collection;
import java.util.Set;

/**
 * Keeps members who stopped coming while the shop still owes them something: an order not finished yet, or a
 * 반품·교환·취소 still to handle. Purging them would delete the account their refund goes to ({@link ShopMemberDataCleaner}).
 */
@Component
public class ShopIdleMemberKeeper implements IdleMemberKeeper {

    private final ShopOrderRepository orders;

    public ShopIdleMemberKeeper(ShopOrderRepository orders) {
        this.orders = orders;
    }

    @Override
    public Set<Long> kept(Collection<Long> memberIds, Instant lastVisitBefore) {
        return orders.findMembersWithOpenOrders(memberIds, ReturnStatus.OPEN);
    }
}
