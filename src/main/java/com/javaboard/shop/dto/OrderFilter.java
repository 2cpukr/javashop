package com.javaboard.shop.dto;

import com.javaboard.shop.domain.OrderStatus;

import java.time.LocalDate;

/**
 * The orders list's filters: a status tab (or 일부 발송, 현금영수증 발행 전 {@code receiptPending}, 반품·교환·취소 요청 {@code returnsOpen}), order days {@code from}–{@code to}, a search of
 * {@code field} (invoice 송장 번호, recipient 받는 분, product 상품, depositor 입금자명) and a carrier name. Empty ones
 * are left out.
 */
public record OrderFilter(OrderStatus status, boolean partial, boolean receiptPending, boolean returnsOpen, LocalDate from, LocalDate to,
                          String field, String q, String carrier) {

    public static final OrderFilter ALL = new OrderFilter(null, false, false, false, null, null, null, null, null);

    public OrderFilter {
        q = q == null || q.isBlank() ? null : q.strip();
        carrier = carrier == null || carrier.isBlank() ? null : carrier.strip();
        field = field == null || field.isBlank() ? "invoice" : field;
    }

    /** The searched text for {@code name}, or null when another field (or nothing) is searched. */
    public String search(String name) {
        return q != null && name.equals(field) ? q : null;
    }

    /** A LIKE pattern of the searched text for {@code name}. */
    public String like(String name) {
        var text = search(name);
        return text == null ? null : "%" + text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}
