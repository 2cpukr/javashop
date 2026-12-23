package com.javaboard.shop.service;

import com.javaboard.shop.dto.CategoryItem;
import com.javaboard.shop.dto.ProductCard;
import com.javaboard.service.editor.RenderContext;
import com.javaboard.service.editor.RichDocuments;
import com.javaboard.shop.dto.ProductDetail;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** What visitors see of the shop: categories, visible products and one product. The web pages and the app share it. */
@Service
@Transactional(readOnly = true)
public class ShopCatalog {

    public static final int PAGE_SIZE = 24;
    static final int MAX_SEARCH_LENGTH = 50;

    private final ShopCategoryRepository categories;
    private final ShopProductRepository products;
    private final ShopImages images;
    private final RichDocuments documents;
    private final ShopProductOptions options;

    public ShopCatalog(ShopCategoryRepository categories, ShopProductRepository products, ShopImages images,
                       RichDocuments documents, ShopProductOptions options) {
        this.options = options;
        this.categories = categories;
        this.products = products;
        this.images = images;
        this.documents = documents;
    }

    public List<CategoryItem> categories() {
        return categories.findItems();
    }

    /** One page (from 0) of visible products in that order; {@code query} matches part of the name, any case. */
    public Page<ProductCard> products(Long categoryId, String query, int page, ProductSort sort) {
        return products.findCards(categoryId, namePattern(query),
                PageRequest.of(Math.max(page, 0), PAGE_SIZE, sort.sort()));
    }

    public Optional<ProductDetail> product(Long id) {
        return products.findByIdAndVisibleTrue(id).map(product -> ProductDetail.of(product,
                product.getDescriptionDoc() == null ? null
                        : documents.render(product.getDescriptionDoc(), new RenderContext(images.shown(id))),
                images.photoUrls(id), options.of(product, true)));
    }

    static String namePattern(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        var words = query.strip();
        if (words.length() > MAX_SEARCH_LENGTH) {
            words = words.substring(0, MAX_SEARCH_LENGTH);
        }
        var escaped = words.toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
