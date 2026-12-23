package com.javaboard.shop.dto;

import com.javaboard.shop.domain.ShopPayment;

import java.time.Instant;

/**
 * A card order's payment as the member and the administrators see it: how it was paid (Toss's method, the card company
 * or easy-pay service), the approval number and time, Toss's receipt, and what was canceled.
 */
public record PaymentInfo(String method, String company, String approvalNumber, Instant approvedAt, String receiptUrl,
                          long amount, long canceledAmount) {

    /** The payment, or null when it was never approved. */
    public static PaymentInfo of(ShopPayment payment) {
        if (payment == null || !payment.approved()) {
            return null;
        }
        return new PaymentInfo(payment.getMethod(), payment.getCardCompany(), payment.getApprovalNumber(),
                payment.getApprovedAt(), payment.getReceiptUrl(), payment.getAmount(), payment.getCanceledAmount());
    }

    /** "카드 (신한) · 승인 30012345". */
    public String summary() {
        return (method == null ? "카드" : method) + (company == null ? "" : " (" + company + ")")
                + (approvalNumber == null ? "" : " · 승인 " + approvalNumber);
    }
}
