package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.domain.ReturnStatus;
import com.javaboard.shop.domain.ShopOrderItem;
import com.javaboard.shop.domain.ShopRefundAccount;
import com.javaboard.shop.domain.ShopReturn;
import com.javaboard.shop.domain.ShopReturnItem;
import com.javaboard.shop.dto.ReturnView;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopRefundAccountRepository;
import com.javaboard.shop.repository.ShopReturnItemRepository;
import com.javaboard.shop.repository.ShopReturnRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Keeps and reads an order's 반품·교환·취소 requests, their products and refund accounts (members' and admins' sides share it). */
@Service
@Transactional
public class ShopReturnRecords {

    private final ShopReturnRepository returns;
    private final ShopReturnItemRepository returnItems;
    private final ShopOrderItemRepository orderItems;
    private final ShopRefundAccountRepository accounts;

    public ShopReturnRecords(ShopReturnRepository returns, ShopReturnItemRepository returnItems,
                             ShopOrderItemRepository orderItems, ShopRefundAccountRepository accounts) {
        this.returns = returns;
        this.returnItems = returnItems;
        this.orderItems = orderItems;
        this.accounts = accounts;
    }

    public ShopReturn save(ShopReturn request, Collection<ShopOrderItem> items, ShopRefundAccount account) {
        var saved = returns.save(request);
        returnItems.saveAll(items.stream().map(item -> new ShopReturnItem(saved.getId(), item.getId(), item.getQuantity()))
                .toList());
        if (account != null) {
            accounts.save(new ShopRefundAccount(saved.getId(), account.getBank(), account.getAccountNumber(),
                    account.getHolder()));
        }
        return saved;
    }

    public ShopReturn lock(Long id) {
        return returns.lockById(id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "요청을 찾을 수 없습니다."));
    }

    @Transactional(readOnly = true)
    public List<ShopReturn> ofOrder(Long orderId) {
        return returns.findByOrderIdOrderById(orderId);
    }

    /** What the requests' refunds gave back so far. */
    static long refunded(List<ShopReturn> requests) {
        return requests.stream().map(ShopReturn::getRefundAmount).filter(Objects::nonNull).mapToLong(Long::longValue).sum();
    }

    /** The order lines asked back by requests that were not refused (they cannot be asked again). */
    @Transactional(readOnly = true)
    public Set<Long> takenItems(List<ShopReturn> requests) {
        var kept = requests.stream().filter(request -> request.getStatus() != ReturnStatus.REJECTED)
                .map(ShopReturn::getId).toList();
        return kept.isEmpty() ? Set.of() : returnItems.findByReturnIdIn(kept).stream()
                .map(ShopReturnItem::getOrderItemId).collect(Collectors.toSet());
    }

    /** The order items a request takes back. */
    @Transactional(readOnly = true)
    public List<ShopOrderItem> itemsOf(ShopReturn request) {
        var ids = returnItems.findByReturnIdIn(List.of(request.getId())).stream().map(ShopReturnItem::getOrderItemId)
                .collect(Collectors.toSet());
        return orderItems.findByOrderIdOrderById(request.getOrderId()).stream().filter(item -> ids.contains(item.getId()))
                .toList();
    }

    public Optional<ShopRefundAccount> account(Long returnId) {
        return accounts.findById(returnId);
    }

    /** The request ended: its account is deleted {@link ShopRefundAccount#KEEP} from now. */
    public void endKeepingAccount(Long returnId) {
        accounts.findById(returnId).ifPresent(ShopRefundAccount::endKeeping);
    }

    @Transactional(readOnly = true)
    public long openOrderCount() {
        return returns.countOrdersWith(ReturnStatus.OPEN);
    }

    /** The order's requests, oldest first, as the member and the administrators read them. */
    @Transactional(readOnly = true)
    public List<ReturnView> views(Long orderId) {
        var requests = returns.findByOrderIdOrderById(orderId);
        if (requests.isEmpty()) {
            return List.of();
        }
        var ids = requests.stream().map(ShopReturn::getId).toList();
        var items = orderItems.findByOrderIdOrderById(orderId).stream()
                .collect(Collectors.toMap(ShopOrderItem::getId, Function.identity()));
        Map<Long, List<String>> labels = returnItems.findByReturnIdIn(ids).stream()
                .filter(line -> items.containsKey(line.getOrderItemId()))
                .collect(Collectors.groupingBy(ShopReturnItem::getReturnId,
                        Collectors.mapping(line -> items.get(line.getOrderItemId()).label(), Collectors.toList())));
        var withAccount = accounts.findAllById(ids).stream().map(ShopRefundAccount::getReturnId).collect(Collectors.toSet());
        return requests.stream().map(request -> new ReturnView(request.getId(), request.getKind().name(),
                request.getKind().label(), request.getReason() == null ? null : request.getReason().label(),
                request.getReason() != null && request.getReason().memberPays(), request.getDetail(),
                request.getStatus().name(), request.getStatus().label(), request.getStatus().open(),
                labels.getOrDefault(request.getId(), List.of()), request.getGoods(), request.getReturnShipping(),
                request.expectedRefund(), request.getRefundAmount(), request.getRejectReason(), request.getCarrierName(),
                request.getInvoice(), request.getCreatedAt(), withAccount.contains(request.getId()))).toList();
    }
}
