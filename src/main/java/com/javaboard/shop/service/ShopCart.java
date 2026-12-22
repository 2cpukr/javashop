package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.domain.ShopCartItem;
import com.javaboard.shop.dto.CartLine;
import com.javaboard.shop.repository.ShopCartItemRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** A member's cart: lines of a product with or without installation. The web pages and the app share it. */
@Service
@Transactional
public class ShopCart {

    private final ShopCartItemRepository items;
    private final ShopProductRepository products;

    public ShopCart(ShopCartItemRepository items, ShopProductRepository products) {
        this.items = items;
        this.products = products;
    }

    @Transactional(readOnly = true)
    public List<CartLine> lines(Long userId) {
        return items.findLines(userId);
    }

    @Transactional(readOnly = true)
    public long count(Long userId) {
        return items.countByUserId(userId);
    }

    /** Adds the quantity to the line of that product and choice, making the line if there is none. */
    public void add(Long userId, Long productId, boolean install, int quantity) {
        var product = products.findByIdAndVisibleTrue(productId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다."));
        if (install && !product.isInstallAvailable()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "install", "이 상품은 설치를 고를 수 없습니다.");
        }
        items.findByUserIdAndProductIdAndInstall(userId, productId, install).ifPresentOrElse(
                line -> line.setQuantity(line.getQuantity() + Math.max(quantity, 1)),
                () -> items.save(new ShopCartItem(userId, productId, install, quantity)));
    }

    public void setQuantity(Long userId, Long itemId, int quantity) {
        line(userId, itemId).setQuantity(quantity);
    }

    public void remove(Long userId, Long itemId) {
        items.delete(line(userId, itemId));
    }

    /** Empties the cart once its lines became an order. */
    void clear(Long userId) {
        items.deleteAllOfUser(userId);
    }

    private ShopCartItem line(Long userId, Long itemId) {
        return items.findByIdAndUserId(itemId, userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "장바구니에 없는 상품입니다."));
    }
}
