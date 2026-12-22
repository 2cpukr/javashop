package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.dto.AdminProductRow;
import com.javaboard.shop.dto.AdminProductView;
import com.javaboard.shop.dto.ProductRequest;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Products for the shop's administrators: the list (hidden ones too), adding and changing, each audited. */
@Service
@Transactional
public class ShopProductAdmin {

    public static final int PAGE_SIZE = 30;

    private final ShopProductRepository products;
    private final ShopCategoryRepository categories;
    private final AuditRecorder audit;

    public ShopProductAdmin(ShopProductRepository products, ShopCategoryRepository categories, AuditRecorder audit) {
        this.products = products;
        this.categories = categories;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<AdminProductRow> list(Long categoryId, String search, int page) {
        return products.findAdminRows(categoryId, ShopCatalog.namePattern(search),
                PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE));
    }

    @Transactional(readOnly = true)
    public AdminProductView get(Long id) {
        return AdminProductView.of(find(id));
    }

    public AdminProductView create(ProductRequest request) {
        checkCategory(request.categoryId());
        var product = new ShopProduct(request.categoryId(), request.name().strip(), request.descriptionText(),
                request.price(), request.shippingFeeOrZero(), request.stockOrZero());
        apply(product, request);
        product = products.save(product);
        audit.recordAdminAction(ShopAuditAction.SHOP_PRODUCT_CREATE, String.valueOf(product.getId()));
        return AdminProductView.of(product);
    }

    public AdminProductView update(Long id, ProductRequest request) {
        var product = find(id);
        checkCategory(request.categoryId());
        product.change(request.categoryId(), request.name().strip(), request.descriptionText(), request.price(),
                request.shippingFeeOrZero(), request.stockOrZero());
        apply(product, request);
        audit.recordAdminAction(ShopAuditAction.SHOP_PRODUCT_UPDATE, String.valueOf(id));
        return AdminProductView.of(product);
    }

    private static void apply(ShopProduct product, ProductRequest request) {
        if (request.installAvailable() && request.installFee() == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "installFee", "설치비를 입력해 주세요.");
        }
        product.offerInstallation(request.installAvailable() ? request.installFee() : null);
        product.setVisible(request.visible());
    }

    private void checkCategory(Long categoryId) {
        if (categoryId != null && !categories.existsById(categoryId)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "categoryId", "없는 분류입니다.");
        }
    }

    private ShopProduct find(Long id) {
        return products.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다."));
    }
}
