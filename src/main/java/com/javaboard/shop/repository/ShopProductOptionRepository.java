package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopProductOption;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface ShopProductOptionRepository extends JpaRepository<ShopProductOption, Long> {

    /** The product's choices then its extras, each in their order. */
    List<ShopProductOption> findByProductIdOrderByExtraAscSortOrderAsc(Long productId);

    /** Takes the quantity from the option's stock if it is on sale and has enough; 0 rows when it does not. */
    @Modifying(flushAutomatically = true)
    @Query("update ShopProductOption o set o.stock = o.stock - :quantity where o.id = :id and o.onSale = true and o.stock >= :quantity")
    int takeStock(Long id, int quantity);

    @Modifying(flushAutomatically = true)
    @Query("update ShopProductOption o set o.stock = o.stock + :quantity where o.id = :id")
    int returnStock(Long id, int quantity);

    @Modifying(flushAutomatically = true)
    @Query("delete from ShopProductOption o where o.id in :ids")
    void deleteByIds(Collection<Long> ids);
}
