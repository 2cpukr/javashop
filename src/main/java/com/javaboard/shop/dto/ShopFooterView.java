package com.javaboard.shop.dto;

import java.util.List;

/**
 * The shop footer as its pages draw it: the top line's items, the rows of links and the text lines. An item with a
 * link has {@code href}; a bold one (written {@code **이름**}) has {@code bold}.
 */
public record ShopFooterView(List<Item> top, List<List<Item>> links, List<Item> text) {

    public record Item(String text, String href, boolean bold) {
    }
}
