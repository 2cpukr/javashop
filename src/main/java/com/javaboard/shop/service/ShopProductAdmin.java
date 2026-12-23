package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.service.editor.EditorFeatures;
import com.javaboard.service.editor.RichDocuments;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.dto.AdminProductRow;
import com.javaboard.shop.dto.AdminProductView;
import com.javaboard.shop.dto.ProductEditView;
import com.javaboard.shop.dto.ProductOptions;
import com.javaboard.shop.dto.ProductRequest;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Products for the shop's administrators: the list (hidden ones too), the edit page with photos and the description in
 * javaboard's web editor (checked like a post: only what the editor allows, HTML always written by the site), adding
 * and changing, each audited (a change with its old and new prices, {@link ShopPriceWatch}).
 */
@Service
@Transactional
public class ShopProductAdmin {

    public static final int PAGE_SIZE = 30;

    private final ShopProductRepository products;
    private final ShopCategoryRepository categories;
    private final ShopImages images;
    private final RichDocuments documents;
    private final EditorFeatures features;
    private final AuditRecorder audit;
    private final ShopProductOptions options;
    private final ShopPriceWatch prices;

    public ShopProductAdmin(ShopProductRepository products, ShopCategoryRepository categories, ShopImages images,
                            RichDocuments documents, EditorFeatures features, AuditRecorder audit,
                            ShopProductOptions options, ShopPriceWatch prices) {
        this.options = options;
        this.prices = prices;
        this.products = products;
        this.categories = categories;
        this.images = images;
        this.documents = documents;
        this.features = features;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<AdminProductRow> list(Long categoryId, String search, int page) {
        return products.findAdminRows(categoryId, ShopCatalog.namePattern(search),
                PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE));
    }

    /** The edit page of a product, or of a new one ({@code id} null). */
    @Transactional(readOnly = true)
    public ProductEditView edit(Long id) {
        var product = id == null ? null : find(id);
        return new ProductEditView(product == null ? null : AdminProductView.of(product),
                product == null ? List.of() : images.photos(id), features.form(startDoc(product), ShopImages.ADMIN_URL,
                images.maxBytes()), product == null ? ProductOptions.NONE : options.of(product, false));
    }

    public AdminProductView create(ProductRequest request) {
        checkCategory(request.categoryId());
        var product = new ShopProduct(request.categoryId(), request.name().strip(), "", request.price(),
                request.shippingFeeOrZero(), request.stockOrZero());
        apply(product, request);
        product = products.save(product);
        options.save(product, request.optionsOrNone(), request.stockOrZero());
        describe(product, request);
        audit.recordAdminAction(ShopAuditAction.SHOP_PRODUCT_CREATE, String.valueOf(product.getId()));
        return AdminProductView.of(product);
    }

    public AdminProductView update(Long id, ProductRequest request) {
        var product = find(id);
        checkCategory(request.categoryId());
        var before = prices.prices(product);
        product.change(request.categoryId(), request.name().strip(), product.getDescription(), request.price(),
                request.shippingFeeOrZero(), request.stockOrZero());
        apply(product, request);
        options.save(product, request.optionsOrNone(), request.stockOrZero());
        describe(product, request);
        audit.recordAdminAction(ShopAuditAction.SHOP_PRODUCT_UPDATE, String.valueOf(id), prices.changed(product, before));
        return AdminProductView.of(product);
    }

    /** The description (checked document and its text) and the photos; images it no longer shows are deleted. */
    private void describe(ShopProduct product, ProductRequest request) {
        String doc = null;
        String text = request.content() == null ? "" : request.content().strip();
        Set<Long> bodyImages = Set.of();
        if (request.contentDoc() != null && !request.contentDoc().isBlank()) {
            var checked = documents.check(request.contentDoc());
            if (checked.text().length() > ProductRequest.MAX_DESCRIPTION) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "content", "설명은 20,000자까지입니다.");
            }
            doc = checked.json();
            text = checked.text();
            bodyImages = checked.images();
        }
        product.describe(doc, text);
        product.setCoverImage(images.keep(product.getId(), request.photoIds(), bodyImages));
    }

    /** The editor starts from the product's document, or its text (a product saved before the editor), or nothing. */
    private String startDoc(ShopProduct product) {
        if (product != null && product.getDescriptionDoc() != null) {
            try {
                return documents.check(product.getDescriptionDoc()).json();
            } catch (BusinessException unreadable) {
                // start from its text below
            }
        }
        return RichDocuments.fromText(product == null ? "" : product.getDescription());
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
