package com.javaboard.shop.domain;

/** What a member asks for an order: 반품 (money back for received products), 교환 (the same products again), or 취소 (the whole paid order, before it is sent). */
public enum ReturnKind {
    RETURN("반품"),
    EXCHANGE("교환"),
    CANCEL("취소");

    private final String label;

    ReturnKind(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Whether the shop pays money back (and so needs the member's account). */
    public boolean refunds() {
        return this != EXCHANGE;
    }
}
