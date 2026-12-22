package com.javaboard.shop.domain;

/** Where an order is: 주문(입금 대기) → 입금 확인 → 준비 → 배송·설치 → 완료, or 취소. */
public enum OrderStatus {
    AWAITING_DEPOSIT("입금 대기"),
    PAID("입금 확인"),
    PREPARING("준비"),
    SHIPPING("배송·설치"),
    DONE("완료"),
    CANCELED("취소");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
