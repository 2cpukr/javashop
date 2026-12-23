package com.javaboard.shop.domain;

import java.util.List;

/** Where a request is: 접수 대기 → 회수 중 → 도착 확인 → 환불 완료 (반품·취소) or 교환 끝; 거절 at any open step. */
public enum ReturnStatus {
    REQUESTED("접수 대기"),
    PICKING_UP("회수 중"),
    ARRIVED("도착 확인"),
    REFUNDED("환불 완료"),
    EXCHANGED("교환 끝"),
    REJECTED("거절");

    private final String label;

    ReturnStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Still to be handled by the shop. */
    public boolean open() {
        return OPEN.contains(this);
    }

    /** The statuses still to be handled by the shop. */
    public static final List<ReturnStatus> OPEN = List.of(REQUESTED, PICKING_UP, ARRIVED);
}
