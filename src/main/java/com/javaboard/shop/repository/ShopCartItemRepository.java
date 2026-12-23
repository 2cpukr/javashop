package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopCartItem;
import com.javaboard.shop.dto.CartLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShopCartItemRepository extends JpaRepository<ShopCartItem, Long> {

    /**
     * The member's lines: an option's line is named after it ("서버 (Xeon / 32GB)", "레일 키트 (서버 추가 상품)") and priced
     * by it (a choice adds to the product's price, an extra has its own); a product that has choices cannot be ordered
     * without one (a line put in before its choices were made).
     */
    @Query("""
            select new com.javaboard.shop.dto.CartLine(c.id, p.id, p.categoryId,
                case when o.id is null then p.name when o.extra = true then concat(o.label, ' (', p.name, ' 추가 상품)')
                    else concat(p.name, ' (', o.label, ')') end,
                case when o.id is null then p.price when o.extra = true then o.price else p.price + o.price end,
                c.install, p.installFee, c.quantity, p.shippingFee, coalesce(o.stock, p.stock),
                case when p.visible = true and (c.install = false or p.installAvailable = true)
                    and (o.id is null and p.optionGroups is null or o.onSale = true) then true else false end,
                p.coverImage, c.optionId, coalesce(o.extra, false), true)
            from ShopCartItem c join ShopProduct p on p.id = c.productId left join ShopProductOption o on o.id = c.optionId
            where c.userId = :userId order by c.id""")
    List<CartLine> findLines(Long userId);

    Optional<ShopCartItem> findByUserIdAndProductIdAndInstallAndOptionId(Long userId, Long productId, boolean install, Long optionId);

    Optional<ShopCartItem> findByUserIdAndProductIdAndInstallAndOptionIdIsNull(Long userId, Long productId, boolean install);

    /** Takes the removed options' lines out of every cart. */
    @Modifying(flushAutomatically = true)
    @Query("delete from ShopCartItem c where c.optionId in :optionIds")
    void deleteByOptionIds(Collection<Long> optionIds);

    Optional<ShopCartItem> findByIdAndUserId(Long id, Long userId);

    long countByUserId(Long userId);
}
