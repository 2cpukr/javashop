package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.domain.ShopCartItem;
import com.javaboard.shop.domain.ShopOrderItem;
import com.javaboard.shop.dto.CartLine;
import com.javaboard.shop.repository.ShopConsentRepository;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopProductOptionRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

/**
 * Stock taken by an order (at most so much held by one member without paying) and put back by a cancel or a return. A product without options has one stock; a choice
 * has its own and is also counted in its product's (their sum); an extra has only its own.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class ShopStock {

    private final ShopProductRepository products;
    private final ShopProductOptionRepository options;
    private final ShopOrderItemRepository orderItems;
    private final ShopConsentRepository consents;

    public ShopStock(ShopProductRepository products, ShopProductOptionRepository options,
                     ShopOrderItemRepository orderItems, ShopConsentRepository consents) {
        this.products = products;
        this.options = options;
        this.orderItems = orderItems;
        this.consents = consents;
    }

    /** Orders of one member that may wait for their payment at the same time. */
    public static final int MAX_UNPAID_ORDERS = 5;

    /**
     * Refuses another unpaid order of a member with {@link #MAX_UNPAID_ORDERS} of them, or one that would make their
     * unpaid orders hold more than {@link ShopCartItem#MAX_QUANTITY} of a product: each holds its stock until its
     * deposit time passes, so one member could otherwise make the shop look sold out without paying.
     */
    public void checkHeld(Long userId, List<CartLine> lines) {
        // The member's row (made with their first order) keeps orders sent at once from being counted together.
        consents.lock(userId);
        var orders = new HashSet<Object>();
        var held = new HashMap<Long, Integer>();
        for (var line : orderItems.findUnpaidLines(userId)) {
            orders.add(line[0]);
            if (line[1] != null) {
                held.merge((Long) line[1], (Integer) line[2], Integer::sum);
            }
        }
        if (orders.size() >= MAX_UNPAID_ORDERS) {
            throw new BusinessException(HttpStatus.CONFLICT, "결제를 기다리는 주문이 " + orders.size()
                    + "개 있습니다. 결제하거나 취소한 뒤 다시 주문해 주세요.");
        }
        for (var line : lines) {
            var before = held.getOrDefault(line.productId(), 0);
            var asked = lines.stream().filter(one -> one.productId().equals(line.productId())).mapToInt(CartLine::quantity).sum();
            if (before > 0 && before + asked > ShopCartItem.MAX_QUANTITY) {
                throw new BusinessException(HttpStatus.CONFLICT, line.name() + ": 결제를 기다리는 주문까지 합쳐 "
                        + ShopCartItem.MAX_QUANTITY + "개까지 주문할 수 있습니다. 앞선 주문을 결제하거나 취소해 주세요.");
            }
        }
    }

    /** Takes the line's quantity; false (nothing taken of the option alone) when there is not enough. */
    public boolean take(CartLine line) {
        if (line.optionId() == null) {
            return products.takeStock(line.productId(), line.quantity()) == 1;
        }
        if (options.takeStock(line.optionId(), line.quantity()) == 0) {
            return false;
        }
        return line.extra() || products.takeStock(line.productId(), line.quantity()) == 1;
    }

    /** Puts the ordered quantity back (a choice or an extra since deleted takes nothing back). */
    public void giveBack(ShopOrderItem item) {
        if (item.getProductId() == null) {
            return;
        }
        if (item.getOptionId() == null) {
            products.returnStock(item.getProductId(), item.getQuantity());
        } else if (options.returnStock(item.getOptionId(), item.getQuantity()) == 1 && !item.isOptionExtra()) {
            products.returnStock(item.getProductId(), item.getQuantity());
        }
    }
}
