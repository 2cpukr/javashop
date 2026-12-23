package com.javaboard.shop.domain;

/** How an order is paid: 무통장 입금, or 카드·간편결제 through the PG (토스페이먼츠) once the shop turns it on. */
public enum PaymentMethod {
    BANK_TRANSFER("무통장 입금"),
    CARD("카드·간편결제");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
