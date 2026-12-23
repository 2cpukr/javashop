package com.javaboard.shop.controller;

import com.javaboard.shop.dto.CategoryItem;
import com.javaboard.shop.dto.ProductCard;
import com.javaboard.shop.dto.ProductDetail;
import com.javaboard.shop.dto.ReviewSummary;
import com.javaboard.shop.service.ProductSort;
import com.javaboard.shop.service.ShopCatalog;
import com.javaboard.shop.service.ShopReviews;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/**
 * The catalog for the shop app (javashop-react), open to visitors like the web pages. Under {@code /shop/api/v1}, not
 * javaboard's {@code /api/v1}, whose addresses need a signed-in app. Member actions (cart, orders) will use the app's
 * sign-in under {@code /api/v1/shop}.
 */
@RestController
@RequestMapping(ShopCatalogApiController.BASE)
public class ShopCatalogApiController {

    public static final String BASE = "/shop/api/v1";

    private final ShopCatalog catalog;
    private final ShopReviews reviews;

    public ShopCatalogApiController(ShopCatalog catalog, ShopReviews reviews) {
        this.catalog = catalog;
        this.reviews = reviews;
    }

    @GetMapping("/categories")
    public List<CategoryItem> categories() {
        return catalog.categories();
    }

    @GetMapping("/products")
    public ProductPage products(@RequestParam(required = false) Long category, @RequestParam(required = false) String q,
                                @RequestParam(defaultValue = "1") int page,
                                @RequestParam(required = false) String sort) {
        var products = catalog.products(category, q, page - 1, ProductSort.of(sort));
        return new ProductPage(products.getContent(), products.getTotalElements(), products.getNumber() + 1,
                products.getTotalPages(), products.hasNext(),
                reviews.summaries(products.getContent().stream().map(ProductCard::id).toList()));
    }

    @GetMapping("/products/{id}")
    public ProductDetail product(@PathVariable Long id) {
        return catalog.product(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    /**
     * One page of products, numbered from 1 like javaboard's app lists ({@code page}, {@code totalPages}, {@code total}):
     * the cards and whether another page follows, and the shown reviews of the products that have any (by product id).
     * A page below 1 is the first.
     */
    public record ProductPage(List<ProductCard> items, long total, int page, int totalPages, boolean hasNext,
                              Map<Long, ReviewSummary> reviews) {
    }
}
