package com.javaboard.shop.domain;

import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Pattern;

/** 현금영수증 the member asks for with a bank-transfer order: 소득공제 (a phone number) or 지출증빙 (a business number). */
public enum CashReceipt {
    PERSONAL("개인 소득공제", "휴대폰 번호", Pattern.compile("01[0-9]-?[0-9]{3,4}-?[0-9]{4}")),
    BUSINESS("사업자 지출증빙", "사업자등록번호", Pattern.compile("[0-9]{3}-?[0-9]{2}-?[0-9]{5}"));

    private final String label;
    private final String numberLabel;
    private final Pattern number;

    CashReceipt(String label, String numberLabel, Pattern number) {
        this.label = label;
        this.numberLabel = numberLabel;
        this.number = number;
    }

    public String label() {
        return label;
    }

    public String numberLabel() {
        return numberLabel;
    }

    public boolean accepts(String value) {
        return value != null && number.matcher(value).matches();
    }

    /** The kind of the form's value; empty for none ("신청 안 함") or an unknown one. */
    public static Optional<CashReceipt> of(String name) {
        return Arrays.stream(values()).filter(value -> value.name().equals(name)).findFirst();
    }
}
