package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.dto.AdminProductRow;
import com.javaboard.shop.dto.ProductCard;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface ShopProductRepository extends JpaRepository<ShopProduct, Long> {

    /** Visible products, newest first, of one category ({@code null} = all) whose name has the words ({@code null} = any). */
    @Query(value = """
            select new com.javaboard.shop.dto.ProductCard(p.id, p.categoryId, p.name, p.price, p.shippingFee, p.stock,
                p.installAvailable, p.coverImage, true)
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

    /** Takes the quantity from the stock if the product is shown and has enough; 0 rows when it does not. */
    @Modifying(flushAutomatically = true)
    @Query("update ShopProduct p set p.stock = p.stock - :quantity where p.id = :id and p.visible = true and p.stock >= :quantity")
    int takeStock(Long id, int quantity);

    /** Puts the quantity back (a canceled order). */
    @Modifying(flushAutomatically = true)
    @Query("update ShopProduct p set p.stock = p.stock + :quantity where p.id = :id")
    int returnStock(Long id, int quantity);

    /** Every product, hidden ones too, for the shop's administrators: newest first, without the description. */
    @Query(value = """
            select new com.javaboard.shop.dto.AdminProductRow(p.id, p.categoryId, p.name, p.price, p.shippingFee, p.stock,
                p.installAvailable, p.installFee, p.visible)
            from ShopProduct p
            where (:categoryId is null or p.categoryId = :categoryId)
              and (:name is null or lower(p.name) like :name escape '\\')
            order by p.id desc""",
            countQuery = """
            select count(p) from ShopProduct p
            where (:categoryId is null or p.categoryId = :categoryId)
              and (:name is null or lower(p.name) like :name escape '\\')""")
    Page<AdminProductRow> findAdminRows(Long categoryId, String name, Pageable pageable);

    long countByCategoryId(Long categoryId);

    /** Every product's id and name, for choosing a coupon's product. */
    @Query("select new com.javaboard.shop.dto.CategoryItem(p.id, p.name) from ShopProduct p order by p.name, p.id")
    java.util.List<com.javaboard.shop.dto.CategoryItem> findNames();

    @Query("select new com.javaboard.shop.dto.CategoryItem(p.id, p.name) from ShopProduct p where p.id in :ids")
    java.util.List<com.javaboard.shop.dto.CategoryItem> findNames(java.util.Collection<Long> ids);
}
