package com.javaboard.shop.domain;

/** A name with its middle hidden, as the shop shows it to others (홍길동 → 홍*동, 김철 → 김*). */
public final class NameMask {

    private NameMask() {
    }

    public static String middle(String name) {
        if (name == null || name.length() < 2) {
            return "*";
        }
        if (name.length() == 2) {
            return name.charAt(0) + "*";
        }
        return name.charAt(0) + "*".repeat(name.length() - 2) + name.charAt(name.length() - 1);
    }
}
