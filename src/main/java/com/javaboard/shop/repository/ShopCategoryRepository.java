package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopCategory;
import com.javaboard.shop.dto.CategoryItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ShopCategoryRepository extends JpaRepository<ShopCategory, Long> {

    @Query("select new com.javaboard.shop.dto.CategoryItem(c.id, c.name) from ShopCategory c order by c.sortOrder, c.id")
    List<CategoryItem> findItems();

    List<ShopCategory> findAllByOrderBySortOrderAscIdAsc();

    /** How many products each category has (categories without any are left out). */
    @Query("select p.categoryId, count(p) from ShopProduct p where p.categoryId is not null group by p.categoryId")
    List<Object[]> countProducts();
}
