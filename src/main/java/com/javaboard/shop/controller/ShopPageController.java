package com.javaboard.shop.controller;

import com.javaboard.shop.dto.CategoryItem;
import com.javaboard.shop.service.ProductSort;
import com.javaboard.shop.service.ShopCatalog;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * The shop's catalog pages, in the shop's own frame ({@code shop/fragments.html}, {@link ShopFrameAdvice}): its own
 * header and category bar, no community menus or sidebar.
 */
@Controller
public class ShopPageController {

    public static final String HOME = "/shop";

    private final ShopCatalog catalog;

    public ShopPageController(ShopCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping(HOME)
    public String list(@RequestParam(required = false) Long category, @RequestParam(required = false) String q,
                       @RequestParam(defaultValue = "0") int page, @RequestParam(required = false) String sort,
                       Model model) {
        @SuppressWarnings("unchecked")
        var categories = (List<CategoryItem>) model.getAttribute("categories");
        model.addAttribute("category", category);
        model.addAttribute("categoryName", categories.stream().filter(item -> item.id().equals(category))
                .map(CategoryItem::name).findFirst().orElse("전체"));
        model.addAttribute("q", q);
        var order = ProductSort.of(sort);
        model.addAttribute("sort", order == ProductSort.NEW ? null : order.key());
        model.addAttribute("sorts", ProductSort.values());
        model.addAttribute("sortNow", order);
        model.addAttribute("products", catalog.products(category, q, page, order));
        return "shop/list";
    }

    @GetMapping("/shop/items/{id}")
    public String item(@PathVariable Long id, Model model) {
        var product = catalog.product(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("category", product.categoryId());
        model.addAttribute("product", product);
        return "shop/item";
    }
}
