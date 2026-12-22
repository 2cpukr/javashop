package com.javaboard.shop.controller;

import com.javaboard.security.DatabaseUserPrincipal;
import com.javaboard.shop.service.ShopCatalog;
import com.javaboard.shop.service.ShopSettings;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

/**
 * The shop's web pages, in the shop's own layout ({@code shop/fragments.html}): its own header and category bar, no
 * community menus or sidebar.
 */
@Controller
public class ShopPageController {

    public static final String HOME = "/shop";
    public static final String ITEM = "/shop/items/{id}";

    private final ShopCatalog catalog;
    private final ShopSettings settings;

    public ShopPageController(ShopCatalog catalog, ShopSettings settings) {
        this.catalog = catalog;
        this.settings = settings;
    }

    @GetMapping(HOME)
    public String list(@RequestParam(required = false) Long category, @RequestParam(required = false) String q,
                       @RequestParam(defaultValue = "0") int page, Authentication authentication, Model model) {
        var categories = catalog.categories();
        frame(model, authentication, category);
        model.addAttribute("categories", categories);
        model.addAttribute("categoryName", categories.stream().filter(item -> item.id().equals(category))
                .map(item -> item.name()).findFirst().orElse("전체"));
        model.addAttribute("q", q);
        model.addAttribute("products", catalog.products(category, q, page));
        return "shop/list";
    }

    @GetMapping(ITEM)
    public String item(@PathVariable Long id, Authentication authentication, Model model) {
        var product = catalog.product(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        frame(model, authentication, product.categoryId());
        model.addAttribute("categories", catalog.categories());
        model.addAttribute("product", product);
        return "shop/item";
    }

    /** What the shop header needs: the shop's name, the chosen category and whether a member is signed in. */
    private void frame(Model model, Authentication authentication, Long category) {
        model.addAttribute("shopName", settings.get(ShopSettings.NAME, ShopSettings.DEFAULT_NAME));
        model.addAttribute("category", category);
        model.addAttribute("signedIn", authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof DatabaseUserPrincipal);
    }
}
