package com.javaboard.shop.domain;

/** What a coupon takes money off. An order uses one coupon per cart line and one of each other kind. */
public enum CouponKind {
    PRODUCT("상품 할인", true),
    CATEGORY("분류 할인", true),
    ORDER("주문 금액 할인", false),
    SHIPPING("배송비 할인", false),
    INSTALL("설치비 할인", false);

    private final String label;
    private final boolean perLine;

    CouponKind(String label, boolean perLine) {
        this.label = label;
        this.perLine = perLine;
    }

    public String label() {
        return label;
    }

    /** What it takes off: "1U 랙 서버" (the product or category), "주문 금액", "배송비", "설치비". */
    public String appliesTo(String targetName) {
        return switch (this) {
            case PRODUCT, CATEGORY -> targetName == null ? label : targetName;
            case ORDER -> "주문 금액";
            case SHIPPING -> "배송비";
            case INSTALL -> "설치비";
        };
    }

    /** Whether it is used on one cart line (a product, or a product of a category). */
    public boolean perLine() {
        return perLine;
    }
}
