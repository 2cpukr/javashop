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

    /** The lines with those ids, in the cart's order; all of them when {@code chosen} is empty. */
    @Transactional(readOnly = true)
    public List<CartLine> lines(Long userId, List<Long> chosen) {
        var all = lines(userId);
        return chosen.isEmpty() ? all : all.stream().filter(line -> chosen.contains(line.id())).toList();
    }

    @Transactional(readOnly = true)
    public long count(Long userId) {
        return items.countByUserId(userId);
    }

    /** Adds the quantity to the line of that product and choice, making the line if there is none; its id. */
    public Long add(Long userId, Long productId, boolean install, int quantity) {
        var product = products.findByIdAndVisibleTrue(productId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다."));
        if (install && !product.isInstallAvailable()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "install", "이 상품은 설치를 고를 수 없습니다.");
        }
        var found = items.findByUserIdAndProductIdAndInstall(userId, productId, install);
        if (found.isPresent()) {
            found.get().setQuantity(found.get().getQuantity() + Math.max(quantity, 1));
            return found.get().getId();
        }
        return items.save(new ShopCartItem(userId, productId, install, quantity)).getId();
    }

    /**
     * Moves what a visitor put in the browser's cart into the member's cart after they sign in: each line is added as
     * {@link #add} does; a product no longer shown, or one that cannot be installed when installation was asked, is left out.
     */
    public void merge(Long userId, List<GuestLine> guest) {
        for (var line : guest.stream().limit(MAX_GUEST_LINES).toList()) {
            if (line.productId() == null) {
                continue;
            }
            var product = products.findByIdAndVisibleTrue(line.productId());
            if (product.isEmpty() || (line.install() && !product.get().isInstallAvailable())) {
                continue;
            }
            add(userId, line.productId(), line.install(), line.quantity());
        }
    }

    /** A line of the visitor's cart in the browser. */
    public record GuestLine(Long productId, boolean install, int quantity) {
    }

    static final int MAX_GUEST_LINES = 50;

    public void setQuantity(Long userId, Long itemId, int quantity) {
        line(userId, itemId).setQuantity(quantity);
    }

    public void remove(Long userId, Long itemId) {
        items.delete(line(userId, itemId));
    }

    /** Takes the lines that became an order out of the cart (the others stay). */
    void clear(Long userId, List<CartLine> ordered) {
        items.deleteAllById(ordered.stream().map(CartLine::id).toList());
    }

    private ShopCartItem line(Long userId, Long itemId) {
        return items.findByIdAndUserId(itemId, userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "장바구니에 없는 상품입니다."));
    }
}
