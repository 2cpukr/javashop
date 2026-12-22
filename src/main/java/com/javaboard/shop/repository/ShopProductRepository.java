package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.dto.ProductCard;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface ShopProductRepository extends JpaRepository<ShopProduct, Long> {

    /** Visible products, newest first, of one category ({@code null} = all) whose name has the words ({@code null} = any). */
    @Query(value = """
            select new com.javaboard.shop.dto.ProductCard(p.id, p.categoryId, p.name, p.price, p.shippingFee, p.stock,
                p.installAvailable)
            from ShopProduct p
            where p.visible = true and (:categoryId is null or p.categoryId = :categoryId)
              and (:name is null or lower(p.name) like :name escape '\\')
            order by p.id desc""",
            countQuery = """
            select count(p) from ShopProduct p
            where p.visible = true and (:categoryId is null or p.categoryId = :categoryId)
              and (:name is null or lower(p.name) like :name escape '\\')""")
    Page<ProductCard> findCards(Long categoryId, String name, Pageable pageable);

    Optional<ShopProduct> findByIdAndVisibleTrue(Long id);
}
