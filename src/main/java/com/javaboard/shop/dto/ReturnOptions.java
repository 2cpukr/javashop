package com.javaboard.shop.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * What a member can ask for an order now: products received in the last {@code days} days that are not asked back
 * yet ({@code lines}, until {@code until}), whether the paid order can still be canceled ({@code cancelable}), the
 * one-way return shipping, the requests made so far, and whether it was paid by card ({@code card}: the refund
 * cancels the card payment, so no account is asked).
 */
public record ReturnOptions(List<Line> lines, LocalDate until, int days, long shipping, boolean cancelable,
                            long orderTotal, List<ReturnView> requests, boolean card) {

    /** A product line that can go back; installed products are taken back after asking the shop. */
    public record Line(Long id, String label, long amount) {
    }

    public boolean returnable() {
        return !lines.isEmpty();
    }
}
