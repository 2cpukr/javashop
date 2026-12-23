package com.javaboard.shop.domain;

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
        return this == REQUESTED || this == PICKING_UP || this == ARRIVED;
    }
}
