package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.domain.ShopProductOption;
import com.javaboard.shop.dto.OptionsRequest;
import com.javaboard.shop.dto.ProductOptions;
import com.javaboard.shop.repository.ShopCartItemRepository;
import com.javaboard.shop.repository.ShopProductOptionRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A product's options (선택 옵션 and 추가 상품): read for its page, the app and the admin edit page, and saved from the
 * edit page. Choices are the combinations of up to three option names' values, each with the amount it adds, its stock
 * and whether it is on sale; with choices, the product's stock is their stocks on sale summed.
 */
@Service
@Transactional
public class ShopProductOptions {

    public static final int MAX_GROUPS = 3;
    static final int MAX_VALUES = 30;
    static final int MAX_CHOICES = 200;
    static final int MAX_EXTRAS = 20;
    static final long MAX_PRICE = 100_000_000L;
    static final int MAX_STOCK = 1_000_000;

    private final ShopProductOptionRepository options;
    private final ShopCartItemRepository cartItems;

    public ShopProductOptions(ShopProductOptionRepository options, ShopCartItemRepository cartItems) {
        this.options = options;
        this.cartItems = cartItems;
    }

    /** The product's options; {@code onSaleOnly} for shoppers. */
    @Transactional(readOnly = true)
    public ProductOptions of(ShopProduct product, boolean onSaleOnly) {
        if (product.getId() == null) {
            return ProductOptions.NONE;
        }
        return ProductOptions.of(product.getOptionGroups(),
                options.findByProductIdOrderByExtraAscSortOrderAsc(product.getId()), onSaleOnly);
    }

    /** The option of that product, if it has it. */
    @Transactional(readOnly = true)
    public Optional<ShopProductOption> find(Long productId, Long optionId) {
        return options.findById(optionId).filter(option -> option.getProductId().equals(productId));
    }

    /**
     * Saves the edit page's options: checks the names and values, that each choice is one combination of them (once),
     * and the amounts; keeps the rows with an id, adds the new ones and deletes (and takes out of carts) the others.
     */
    public void save(ShopProduct product, OptionsRequest request, int stockWithoutChoices) {
        var groups = checkGroups(request.groupsOrNone());
        var choices = request.choicesOrNone();
        if (groups.isEmpty() && !choices.isEmpty()) {
            throw invalid("options", "옵션 이름과 값을 먼저 넣어 주세요.");
        }
        if (!groups.isEmpty() && choices.isEmpty()) {
            throw invalid("options", "\"조합 만들기\"를 눌러 조합을 만들어 주세요.");
        }
        if (choices.size() > MAX_CHOICES) {
            throw invalid("options", "조합은 " + MAX_CHOICES + "개까지입니다.");
        }
        var labels = new HashSet<String>();
        for (var choice : choices) {
            if (choice.label() == null || !isCombination(choice.label(), groups) || !labels.add(choice.label())) {
                throw invalid("options", "옵션 값이 바뀌었어요. \"조합 만들기\"를 다시 눌러 주세요.");
            }
        }
        var extras = request.extrasOrNone();
        if (extras.size() > MAX_EXTRAS) {
            throw invalid("extras", "추가 상품은 " + MAX_EXTRAS + "개까지입니다.");
        }
        for (var extra : extras) {
            if (extra.label() == null || extra.label().isBlank() || extra.label().strip().length() > 100) {
                throw invalid("extras", "추가 상품 이름을 100자까지 넣어 주세요.");
            }
        }
        var saved = options.findByProductIdOrderByExtraAscSortOrderAsc(product.getId()).stream()
                .collect(Collectors.toMap(ShopProductOption::getId, Function.identity()));
        var kept = new ArrayList<ShopProductOption>();
        kept.addAll(keep(product, choices, false, saved));
        kept.addAll(keep(product, extras, true, saved));
        var removed = saved.keySet().stream().filter(id -> kept.stream().noneMatch(option -> id.equals(option.getId())))
                .toList();
        if (!removed.isEmpty()) {
            cartItems.deleteByOptionIds(removed);
            options.deleteByIds(removed);
        }
        options.saveAll(kept);
        if (groups.isEmpty()) {
            product.setOptions(null, stockWithoutChoices);
        } else {
            product.setOptions(groups.entrySet().stream()
                    .map(group -> group.getKey() + ":" + String.join(",", group.getValue()))
                    .collect(Collectors.joining("\n")), choicesStock(kept));
        }
    }

    /** A product with choices has their stocks on sale as its own (its list and 품절). */
    static int choicesStock(List<ShopProductOption> options) {
        return options.stream().filter(option -> !option.isExtra() && option.isOnSale())
                .mapToInt(ShopProductOption::getStock).sum();
    }

    private List<ShopProductOption> keep(ShopProduct product, List<OptionsRequest.Row> rows, boolean extra,
                                         Map<Long, ShopProductOption> saved) {
        var kept = new ArrayList<ShopProductOption>();
        var order = 0;
        for (var row : rows) {
            var price = row.price() == null ? 0 : row.price();
            var stock = row.stock() == null ? 0 : row.stock();
            if (price < 0 || price > MAX_PRICE) {
                throw invalid(extra ? "extras" : "options", "옵션 금액은 0원부터 1억 원까지입니다.");
            }
            if (stock < 0 || stock > MAX_STOCK) {
                throw invalid(extra ? "extras" : "options", "옵션 재고는 0개 이상입니다.");
            }
            var option = row.id() == null ? null : saved.get(row.id());
            if (option == null || option.isExtra() != extra) {
                option = new ShopProductOption(product.getId(), extra);
            }
            option.change(row.label().strip(), price, stock, row.onSale() == null || row.onSale(), order++);
            kept.add(option);
        }
        return kept;
    }

    /** The names and their values in order, checked: up to three names, values without "," or "/", once each. */
    private static Map<String, List<String>> checkGroups(List<ProductOptions.Group> groups) {
        var checked = new LinkedHashMap<String, List<String>>();
        for (var group : groups) {
            var name = group.name() == null ? "" : group.name().strip();
            var values = group.values() == null ? List.<String>of()
                    : group.values().stream().map(value -> value == null ? "" : value.strip()).filter(value -> !value.isEmpty())
                    .distinct().toList();
            if (name.isEmpty() && values.isEmpty()) {
                continue;
            }
            if (name.isEmpty() || name.length() > 30 || name.contains(":") || checked.containsKey(name)) {
                throw invalid("options", "옵션 이름을 30자까지, 서로 다르게 넣어 주세요(\":\" 빼고).");
            }
            if (values.isEmpty() || values.size() > MAX_VALUES
                    || values.stream().anyMatch(value -> value.length() > 50 || value.contains(",") || value.contains("/"))) {
                throw invalid("options", name + ": 값을 쉼표로 나눠 " + MAX_VALUES + "개까지 넣어 주세요(값마다 50자, \"/\" 빼고).");
            }
            checked.put(name, values);
        }
        if (checked.size() > MAX_GROUPS) {
            throw invalid("options", "옵션 이름은 " + MAX_GROUPS + "개까지입니다.");
        }
        return checked;
    }

    private static boolean isCombination(String label, Map<String, List<String>> groups) {
        var values = label.split(ShopProductOption.VALUE_SEPARATOR, -1);
        if (values.length != groups.size()) {
            return false;
        }
        var index = 0;
        for (var group : groups.values()) {
            if (!group.contains(values[index++])) {
                return false;
            }
        }
        return true;
    }

    private static BusinessException invalid(String field, String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, field, message);
    }
}
