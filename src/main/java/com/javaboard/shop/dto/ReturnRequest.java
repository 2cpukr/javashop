package com.javaboard.shop.dto;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.domain.ReturnKind;
import com.javaboard.shop.domain.ReturnReason;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.regex.Pattern;

/**
 * A member's 반품 or 교환 (products of the order, a reason) or 취소 request (the whole paid order), with the account to
 * refund into for 반품 and 취소.
 */
public record ReturnRequest(String kind, List<Long> items, String reason, String detail, String bank,
                            String accountNumber, String holder) {

    private static final Pattern ACCOUNT = Pattern.compile("[0-9][0-9-]{5,38}[0-9]");

    public ReturnRequest {
        items = items == null ? List.of() : List.copyOf(items);
        detail = detail == null || detail.isBlank() ? null : detail.strip();
        bank = bank == null ? "" : bank.strip();
        accountNumber = accountNumber == null ? "" : accountNumber.strip();
        holder = holder == null ? "" : holder.strip();
    }

    public ReturnKind kindOf() {
        try {
            return ReturnKind.valueOf(kind == null ? "" : kind);
        } catch (IllegalArgumentException wrong) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "kind", "반품·교환·취소 중 하나를 골라 주세요.");
        }
    }

    /** The reason, required for 반품 and 교환. */
    public ReturnReason reasonOf() {
        return ReturnReason.of(reason).orElseThrow(() ->
                new BusinessException(HttpStatus.BAD_REQUEST, "reason", "이유를 골라 주세요."));
    }

    /** Checks the fields every kind shares: the details' length and, for a refund by bank, the account. */
    public void check(ReturnKind kind, boolean accountNeeded) {
        if (detail != null && detail.length() > 500) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "detail", "자세한 내용은 500자까지 쓸 수 있습니다.");
        }
        if (!kind.refunds() || !accountNeeded) {
            return;
        }
        if (bank.isEmpty() || bank.length() > 30) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "bank", "환불 받을 은행을 입력해 주세요.");
        }
        if (!ACCOUNT.matcher(accountNumber).matches()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "accountNumber", "계좌 번호를 숫자로 입력해 주세요.");
        }
        if (holder.isEmpty() || holder.length() > 30) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "holder", "예금주를 입력해 주세요.");
        }
    }
}
