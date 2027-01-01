package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ReturnStatus;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.domain.ShopOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface ShopOrderRepository extends JpaRepository<ShopOrder, Long> {

    List<ShopOrder> findByUserIdOrderByIdDesc(Long userId);

    /** The member's orders in one state, oldest first (the shop header's deposit notice: usually none or one). */
    List<ShopOrder> findByUserIdAndStatusOrderByIdAsc(Long userId, OrderStatus status);

    Optional<ShopOrder> findByIdAndUserId(Long id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrder o where o.id = :id")
    Optional<ShopOrder> lockById(Long id);

    @Query("select o.id from ShopOrder o where o.status = :status and o.depositDueAt < :now order by o.id")
    List<Long> findDueIds(OrderStatus status, Instant now);

    /** Orders finished before {@code before} whose recipient is still kept, without a 반품·교환·취소 still open. */
    @Query("""
            select o.id from ShopOrder o where o.maskedAt is null and o.closedAt < :before
            and not exists (select r.id from ShopReturn r where r.orderId = o.id and r.status in :open)
            order by o.id""")
    List<Long> findToMask(Instant before, Collection<ReturnStatus> open);

    /** Orders finished before {@code before}, without a 반품·교환·취소 still open. */
    @Query("""
            select o.id from ShopOrder o where o.closedAt < :before
            and not exists (select r.id from ShopReturn r where r.orderId = o.id and r.status in :open)
            order by o.id""")
    List<Long> findToDelete(Instant before, Collection<ReturnStatus> open);

    /** Of these members, those with an order not finished yet or a 반품·교환·취소 still open. */
    @Query("""
            select distinct o.userId from ShopOrder o where o.userId in :userIds
            and (o.closedAt is null
                 or exists (select r.id from ShopReturn r where r.orderId = o.id and r.status in :open))""")
    Set<Long> findMembersWithOpenOrders(Collection<Long> userIds, Collection<ReturnStatus> open);

    /**
     * Orders for the shop's administrators, newest first, by the list's filters ({@code null} or {@code false}: any);
     * {@code invoice} and {@code product} are LIKE patterns, {@code partial} keeps orders sent in part (일부 발송), {@code receiptPending} paid ones whose 현금영수증 is not issued yet, {@code returnsOpen} those with a 반품·교환·취소 request to handle.
     */
    @Query(value = """
            select o from ShopOrder o
            where (:status is null or o.status = :status)
              and (:from is null or o.createdAt >= :from) and (:until is null or o.createdAt < :until)
              and (:depositor is null or o.depositorName = :depositor)
              and (:recipient is null or o.recipientName = :recipient)
              and (:invoice is null or exists (select s.id from ShopShipment s where s.orderId = o.id and s.invoice like :invoice escape '\\'))
              and (:carrier is null or exists (select s.id from ShopShipment s where s.orderId = o.id and s.carrierName = :carrier))
              and (:product is null or exists (select i.id from ShopOrderItem i where i.orderId = o.id and i.productName like :product escape '\\'))
              and (:partial = false or (o.status = com.javaboard.shop.domain.OrderStatus.SHIPPING
                   and exists (select s.id from ShopShipment s where s.orderId = o.id)
                   and exists (select i.id from ShopOrderItem i where i.orderId = o.id and i.install = false and i.shipmentId is null)))
              and (:receiptPending = false or (o.cashReceipt is not null and o.cashReceiptIssuedAt is null
                   and o.status <> com.javaboard.shop.domain.OrderStatus.AWAITING_DEPOSIT
                   and o.status <> com.javaboard.shop.domain.OrderStatus.CANCELED))
              and (:returnsOpen = false or exists (select r.id from ShopReturn r where r.orderId = o.id
                   and r.status in (com.javaboard.shop.domain.ReturnStatus.REQUESTED,
                   com.javaboard.shop.domain.ReturnStatus.PICKING_UP, com.javaboard.shop.domain.ReturnStatus.ARRIVED)))
            order by o.id desc""",
            countQuery = """
            select count(o) from ShopOrder o
            where (:status is null or o.status = :status)
              and (:from is null or o.createdAt >= :from) and (:until is null or o.createdAt < :until)
              and (:depositor is null or o.depositorName = :depositor)
              and (:recipient is null or o.recipientName = :recipient)
              and (:invoice is null or exists (select s.id from ShopShipment s where s.orderId = o.id and s.invoice like :invoice escape '\\'))
              and (:carrier is null or exists (select s.id from ShopShipment s where s.orderId = o.id and s.carrierName = :carrier))
              and (:product is null or exists (select i.id from ShopOrderItem i where i.orderId = o.id and i.productName like :product escape '\\'))
              and (:partial = false or (o.status = com.javaboard.shop.domain.OrderStatus.SHIPPING
                   and exists (select s.id from ShopShipment s where s.orderId = o.id)
                   and exists (select i.id from ShopOrderItem i where i.orderId = o.id and i.install = false and i.shipmentId is null)))
              and (:receiptPending = false or (o.cashReceipt is not null and o.cashReceiptIssuedAt is null
                   and o.status <> com.javaboard.shop.domain.OrderStatus.AWAITING_DEPOSIT
                   and o.status <> com.javaboard.shop.domain.OrderStatus.CANCELED))
              and (:returnsOpen = false or exists (select r.id from ShopReturn r where r.orderId = o.id
                   and r.status in (com.javaboard.shop.domain.ReturnStatus.REQUESTED,
                   com.javaboard.shop.domain.ReturnStatus.PICKING_UP, com.javaboard.shop.domain.ReturnStatus.ARRIVED)))""")
    Page<ShopOrder> findForAdmin(OrderStatus status, Instant from, Instant until, String depositor, String recipient,
                                 String invoice, String carrier, String product, boolean partial, boolean receiptPending,
                                 boolean returnsOpen, Pageable pageable);

    /** How many orders are sent in part: 배송·설치 with a parcel and a product (not installed) still unsent. */
    @Query("""
            select count(o) from ShopOrder o where o.status = com.javaboard.shop.domain.OrderStatus.SHIPPING
              and exists (select s.id from ShopShipment s where s.orderId = o.id)
              and exists (select i.id from ShopOrderItem i where i.orderId = o.id and i.install = false and i.shipmentId is null)""")
    long countPartial();

    /** How many paid orders (not canceled) wait for their 현금영수증 to be issued. */
    @Query("""
            select count(o) from ShopOrder o where o.cashReceipt is not null and o.cashReceiptIssuedAt is null
              and o.status <> com.javaboard.shop.domain.OrderStatus.AWAITING_DEPOSIT
              and o.status <> com.javaboard.shop.domain.OrderStatus.CANCELED""")
    long countReceiptPending();

    @Query("select o.status, count(o) from ShopOrder o group by o.status")
    List<Object[]> countByStatus();
}
