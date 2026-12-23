package com.javaboard.shop.service;

import org.springframework.data.domain.Sort;

import java.util.Arrays;

/** How the product list is ordered (새 상품 first unless the visitor picks another); ties go newest first. */
public enum ProductSort {
    NEW("new", "새 상품", Sort.by(Sort.Order.desc("id"))),
    PRICE_LOW("price", "낮은 가격", Sort.by(Sort.Order.asc("price"), Sort.Order.desc("id"))),
    PRICE_HIGH("price_desc", "높은 가격", Sort.by(Sort.Order.desc("price"), Sort.Order.desc("id"))),
    NAME("name", "이름", Sort.by(Sort.Order.asc("name"), Sort.Order.desc("id")));

    private final String key;
    private final String label;
    private final Sort sort;

    ProductSort(String key, String label, Sort sort) {
        this.key = key;
        this.label = label;
        this.sort = sort;
    }

    public String key() {
        return key;
    }

    public String label() {
        return label;
    }

    Sort sort() {
        return sort;
    }

    /** The sort of the address's {@code sort} value; 새 상품 for none or an unknown one. */
    public static ProductSort of(String key) {
        return Arrays.stream(values()).filter(value -> value.key.equals(key)).findFirst().orElse(NEW);
    }
}
