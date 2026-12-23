package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.domain.ShopCartItem;
import com.javaboard.shop.domain.ShopProductOption;
import com.javaboard.shop.dto.CartLine;
import com.javaboard.shop.repository.ShopCartItemRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * A member's cart: lines of a product (or one of its choices or extras) with or without installation. The web pages and
 * the app share it.
 */
@Service
@Transactional
public class ShopCart {

    private final ShopCartItemRepository items;
    private final ShopProductRepository products;
    private final ShopProductOptions options;

    public ShopCart(ShopCartItemRepository items, ShopProductRepository products, ShopProductOptions options) {
        this.items = items;
        this.products = products;
        this.options = options;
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

    /**
     * Adds the quantity to the line of that product, option ({@code optionId}: one of its choices, which a product
     * with choices needs, or one of its extras) and installation, making the line if there is none; its id.
     */
    public Long add(Long userId, Long productId, Long optionId, boolean install, int quantity) {
        var product = products.findByIdAndVisibleTrue(productId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다."));
        var option = optionId == null ? null : option(productId, optionId);
        if (option == null && product.getOptionGroups() != null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "optionId", "옵션을 골라 주세요.");
        }
        if (option != null && !option.isOnSale()) {
            throw new BusinessException(HttpStatus.CONFLICT, "optionId", "지금은 팔지 않는 옵션입니다.");
        }
        var extra = option != null && option.isExtra();
        if (install && (extra || !product.isInstallAvailable())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "install", "이 상품은 설치를 고를 수 없습니다.");
        }
        var found = optionId == null ? items.findByUserIdAndProductIdAndInstallAndOptionIdIsNull(userId, productId, install)
                : items.findByUserIdAndProductIdAndInstallAndOptionId(userId, productId, install, optionId);
        if (found.isPresent()) {
            found.get().setQuantity(found.get().getQuantity() + Math.max(quantity, 1));
            return found.get().getId();
        }
        return items.save(new ShopCartItem(userId, productId, optionId, install, quantity)).getId();
    }

    /**
     * Adds what the product page picked: its choices and extras ({@code picks}, each "option id:quantity", the product
     * itself {@link #PRODUCT_ALONE}; extras are never installed), or the product alone; the lines' ids. With {@code exactly} ("바로 구매") each line ends with that
     * quantity rather than adding to it.
     */
    public List<Long> add(Long userId, Long productId, boolean install, int quantity, List<String> picks, boolean exactly) {
        var added = new ArrayList<Long>();
        if (picks.isEmpty()) {
            var line = add(userId, productId, null, install, quantity);
            if (exactly) {
                setQuantity(userId, line, quantity);
            }
            return List.of(line);
        }
        for (var pick : picks.stream().limit(MAX_PICKS).toList()) {
            var parts = pick.split(":", 2);
            Long optionId;
            int count;
            try {
                optionId = Long.valueOf(parts[0].strip());
                count = parts.length == 2 ? Integer.parseInt(parts[1].strip()) : 1;
            } catch (NumberFormatException unreadable) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "optionId", "없는 옵션입니다.");
            }
            var alone = optionId == PRODUCT_ALONE;
            var extra = !alone && option(productId, optionId).isExtra();
            var line = add(userId, productId, alone ? null : optionId, install && !extra, count);
            if (exactly) {
                setQuantity(userId, line, count);
            }
            added.add(line);
        }
        return added;
    }

    static final int MAX_PICKS = 30;

    /** The pick of a product without choices itself (beside its extras). */
    public static final long PRODUCT_ALONE = 0;

    private ShopProductOption option(Long productId, Long optionId) {
        return options.find(productId, optionId)
                .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "optionId", "없는 옵션입니다."));
    }

    /**
     * Moves what a visitor put in the browser's cart into the member's cart after they sign in: each line is added as
     * {@link #add} does; a product no longer shown, an option gone or off sale, or installation asked of a product that
     * no longer offers it is left out.
     */
    public void merge(Long userId, List<GuestLine> guest) {
        for (var line : guest.stream().limit(MAX_GUEST_LINES).toList()) {
            if (line.productId() == null) {
                continue;
            }
            try {
                add(userId, line.productId(), line.optionId(), line.install(), line.quantity());
            } catch (BusinessException gone) {
                // a product no longer shown, an option gone or off sale, installation no longer offered
            }
        }
    }

    /** A line of the visitor's cart in the browser. */
    public record GuestLine(Long productId, Long optionId, boolean install, int quantity) {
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
