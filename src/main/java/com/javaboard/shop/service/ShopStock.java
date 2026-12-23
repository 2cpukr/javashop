package com.javaboard.shop.service;

import com.javaboard.shop.domain.ShopOrderItem;
import com.javaboard.shop.dto.CartLine;
import com.javaboard.shop.repository.ShopProductOptionRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stock taken by an order and put back by a cancel or a return. A product without options has one stock; a choice
 * has its own and is also counted in its product's (their sum); an extra has only its own.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class ShopStock {

    private final ShopProductRepository products;
    private final ShopProductOptionRepository options;

    public ShopStock(ShopProductRepository products, ShopProductOptionRepository options) {
        this.products = products;
        this.options = options;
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
