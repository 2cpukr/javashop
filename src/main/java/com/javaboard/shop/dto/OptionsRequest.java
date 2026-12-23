package com.javaboard.shop.dto;

import java.util.List;

/**
 * A product's options as the admin edit page saves them: the option names and values, the choices made from them
 * (one per combination, its label the values joined by " / ") and the extras. A row without {@code id} is new; a saved
 * option left out is deleted (and taken out of carts).
 */
public record OptionsRequest(List<ProductOptions.Group> groups, List<Row> choices, List<Row> extras) {

    public record Row(Long id, String label, Long price, Integer stock, Boolean onSale) {
    }

    public List<ProductOptions.Group> groupsOrNone() {
        return groups == null ? List.of() : groups;
    }

    public List<Row> choicesOrNone() {
        return choices == null ? List.of() : choices;
    }

    public List<Row> extrasOrNone() {
        return extras == null ? List.of() : extras;
    }
}
