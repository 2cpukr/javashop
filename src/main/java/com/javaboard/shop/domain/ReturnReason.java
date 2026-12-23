package com.javaboard.shop.domain;

import java.util.Arrays;
import java.util.Optional;

/** Why products go back; only a change of mind makes the member pay the round-trip shipping. */
public enum ReturnReason {
    CHANGE_OF_MIND("단순 변심", true),
    DEFECT("상품 불량·고장", false),
    WRONG_ITEM("다른 상품이 옴", false),
    DAMAGED("배송 중 파손", false),
    OTHER("기타", false);

    private final String label;
    private final boolean memberPays;

    ReturnReason(String label, boolean memberPays) {
        this.label = label;
        this.memberPays = memberPays;
    }

    public String label() {
        return label;
    }

    public boolean memberPays() {
        return memberPays;
    }

    public static Optional<ReturnReason> of(String name) {
        return Arrays.stream(values()).filter(reason -> reason.name().equals(name)).findFirst();
    }
}
