package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopCartItem;
import com.javaboard.shop.dto.CartLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ShopCartItemRepository extends JpaRepository<ShopCartItem, Long> {

    @Query("""
            select new com.javaboard.shop.dto.CartLine(c.id, p.id, p.categoryId, p.name, p.price, c.install, p.installFee, c.quantity,
                p.shippingFee, p.stock,
                case when p.visible = true and (c.install = false or p.installAvailable = true) then true else false end,
                p.coverImage, true)
            from ShopCartItem c join ShopProduct p on p.id = c.productId
            where c.userId = :userId order by c.id""")
    List<CartLine> findLines(Long userId);

    Optional<ShopCartItem> findByUserIdAndProductIdAndInstall(Long userId, Long productId, boolean install);

    Optional<ShopCartItem> findByIdAndUserId(Long id, Long userId);

    long countByUserId(Long userId);

    @Modifying
    @Query("delete from ShopCartItem c where c.userId = :userId")
    int deleteAllOfUser(Long userId);
}
