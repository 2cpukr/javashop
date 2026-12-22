package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.ShopCategory;
import com.javaboard.shop.dto.AdminCategoryRow;
import com.javaboard.shop.dto.CategoryRequest;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Categories for the shop's administrators: adding, renaming, moving up and down (▲▼, saved at once, as javaboard's
 * board groups) and deleting one without products. Each change is audited.
 */
@Service
@Transactional
public class ShopCategoryAdmin {

    private final ShopCategoryRepository categories;
    private final ShopProductRepository products;
    private final AuditRecorder audit;

    public ShopCategoryAdmin(ShopCategoryRepository categories, ShopProductRepository products, AuditRecorder audit) {
        this.categories = categories;
        this.products = products;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<AdminCategoryRow> list() {
        var counts = new HashMap<Long, Long>();
        for (var row : categories.countProducts()) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        var all = categories.findAllByOrderBySortOrderAscIdAsc();
        var rows = new ArrayList<AdminCategoryRow>();
        for (int i = 0; i < all.size(); i++) {
            var category = all.get(i);
            rows.add(new AdminCategoryRow(category.getId(), category.getName(),
                    counts.getOrDefault(category.getId(), 0L), i == 0, i == all.size() - 1));
        }
        return rows;
    }

    /** Adds a category at the end. */
    public Long create(CategoryRequest request) {
        var all = categories.findAllByOrderBySortOrderAscIdAsc();
        var last = all.isEmpty() ? 0 : all.getLast().getSortOrder();
        var category = categories.save(new ShopCategory(request.name().strip(), last + 1));
        audit.recordAdminAction(ShopAuditAction.SHOP_CATEGORY_CREATE, String.valueOf(category.getId()));
        return category.getId();
    }

    public void rename(Long id, CategoryRequest request) {
        find(id).rename(request.name().strip());
        audit.recordAdminAction(ShopAuditAction.SHOP_CATEGORY_UPDATE, String.valueOf(id));
    }

    /** Swaps the category with the one above ({@code up}) or below it, and numbers them all again from 1. */
    public void move(Long id, boolean up) {
        var all = new ArrayList<>(categories.findAllByOrderBySortOrderAscIdAsc());
        var at = indexOf(all, id);
        var other = up ? at - 1 : at + 1;
        if (other < 0 || other >= all.size()) {
            return;
        }
        all.add(other, all.remove(at));
        for (int i = 0; i < all.size(); i++) {
            all.get(i).placeAt(i + 1);
        }
        audit.recordAdminAction(ShopAuditAction.SHOP_CATEGORY_PLACE, String.valueOf(id), up ? "up" : "down");
    }

    /** Deletes a category that has no products (hidden ones count). */
    public void delete(Long id) {
        var category = find(id);
        if (products.countByCategoryId(id) > 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "상품이 있는 분류는 지울 수 없습니다. 상품의 분류를 먼저 바꿔 주세요.");
        }
        categories.delete(category);
        audit.recordAdminAction(ShopAuditAction.SHOP_CATEGORY_DELETE, String.valueOf(id));
    }

    private static int indexOf(List<ShopCategory> all, Long id) {
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).getId().equals(id)) {
                return i;
            }
        }
        throw notFound();
    }

    private ShopCategory find(Long id) {
        return categories.findById(id).orElseThrow(ShopCategoryAdmin::notFound);
    }

    private static BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "분류를 찾을 수 없습니다.");
    }
}
