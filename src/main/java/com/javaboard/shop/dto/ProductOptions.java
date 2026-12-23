package com.javaboard.shop.dto;

import com.javaboard.shop.domain.ShopProductOption;

import java.util.Arrays;
import java.util.List;

/**
 * A product's options: the choices' names and values ({@code groups}, up to three, such as 메모리: 16GB, 32GB), the
 * choices (one per combination, priced on top of the product) and the extras (bought beside it). The product page
 * and the app get the ones on sale; the admin edit page gets them all.
 */
public record ProductOptions(List<Group> groups, List<Option> choices, List<Option> extras) {

    public static final ProductOptions NONE = new ProductOptions(List.of(), List.of(), List.of());

    /** One option name and its values, in order. */
    public record Group(String name, List<String> values) {
    }

    /** A choice ("Xeon / 32GB", {@code price} added to the product's) or an extra ({@code price} its own). */
    public record Option(Long id, String label, long price, int stock, boolean onSale) {

        public static Option of(ShopProductOption option) {
            return new Option(option.getId(), option.getLabel(), option.getPrice(), option.getStock(), option.isOnSale());
        }

        public boolean soldOut() {
            return stock <= 0;
        }
    }

    /** From the product's saved groups ("이름:값1,값2" a line) and its options; {@code onSaleOnly} for shoppers. */
    public static ProductOptions of(String savedGroups, List<ShopProductOption> options, boolean onSaleOnly) {
        var groups = savedGroups == null || savedGroups.isBlank() ? List.<Group>of()
                : savedGroups.lines().filter(line -> line.contains(":")).map(line -> new Group(
                        line.substring(0, line.indexOf(':')),
                        Arrays.stream(line.substring(line.indexOf(':') + 1).split(",")).filter(value -> !value.isEmpty()).toList()))
                .toList();
        var shown = options.stream().filter(option -> !onSaleOnly || option.isOnSale()).toList();
        return new ProductOptions(groups,
                shown.stream().filter(option -> !option.isExtra()).map(Option::of).toList(),
                shown.stream().filter(ShopProductOption::isExtra).map(Option::of).toList());
    }

    /** Whether a choice must be picked to buy the product. */
    public boolean hasChoices() {
        return !groups.isEmpty();
    }

    /** Whether every choice is sold out (a product with choices is sold out then). */
    public boolean choicesSoldOut() {
        return hasChoices() && choices.stream().allMatch(Option::soldOut);
    }
}
