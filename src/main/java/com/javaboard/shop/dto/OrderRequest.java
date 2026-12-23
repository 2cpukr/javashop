package com.javaboard.shop.dto;

import com.javaboard.shop.domain.CashReceipt;
import com.javaboard.shop.domain.PaymentMethod;
import java.util.List;
import java.util.Optional;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.domain.Recipient;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.regex.Pattern;

/**
 * What the order form sends: who receives it and where, the installation date and request (when a line asks for
 * installation), the depositor's name, whether to keep the address, the shop consent (asked at the first order) and
 * the chosen coupons (none when missing), the cart lines to order ({@code lines}, their ids; none or empty: the whole
 * cart), the 현금영수증 asked for ({@code cashReceipt} PERSONAL or BUSINESS with its number; none: not asked) and how
 * it is paid ({@code payment} CARD, or 무통장 입금 when missing; a card order has no depositor and no 현금영수증).
 */
public record OrderRequest(String name, String phone, String postcode, String address1, String address2,
                           LocalDate installDate, String installRequest, String depositorName, boolean keepAddress,
                           boolean agree, CouponChoice coupons, List<Long> lines, String cashReceipt,
                           String cashReceiptNumber, String payment) {

    public OrderRequest {
        coupons = coupons == null ? CouponChoice.NONE : coupons;
        lines = lines == null ? List.of() : List.copyOf(lines);
    }

    /** How the order is paid: CARD, or 무통장 입금 for anything else. */
    public PaymentMethod paymentMethod() {
        return "CARD".equals(payment) ? PaymentMethod.CARD : PaymentMethod.BANK_TRANSFER;
    }

    /** The 현금영수증 asked for, or none ("신청 안 함"; always none for a card order). */
    public Optional<CashReceipt> receipt() {
        return paymentMethod() == PaymentMethod.CARD ? Optional.empty() : CashReceipt.of(cashReceipt);
    }

    private static final Pattern PHONE = Pattern.compile("[0-9-]{9,20}");
    private static final Pattern POSTCODE = Pattern.compile("[0-9]{5}");

    public Recipient recipient() {
        return new Recipient(trim(name), trim(phone), trim(postcode), trim(address1), blankToNull(address2));
    }

    /** Refuses what an order cannot be made with; {@code today} is the service time zone's date. */
    public void check(LocalDate today, boolean installation, boolean consentNeeded) {
        var to = recipient();
        require(to.name(), 30, "name", "받는 분 이름을 입력해 주세요.");
        if (to.phone() == null || !PHONE.matcher(to.phone()).matches()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "phone", "휴대폰 번호를 숫자로 입력해 주세요.");
        }
        if (to.postcode() == null || !POSTCODE.matcher(to.postcode()).matches()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "postcode", "우편번호 5자리를 입력해 주세요.");
        }
        require(to.address1(), 200, "address1", "주소를 입력해 주세요.");
        if (to.address2() != null && to.address2().length() > 200) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "address2", "상세 주소가 너무 깁니다.");
        }
        if (paymentMethod() == PaymentMethod.BANK_TRANSFER) {
            require(trim(depositorName), 30, "depositorName", "입금자 이름을 입력해 주세요.");
        }
        if (installation && (installDate == null || !installDate.isAfter(today))) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "installDate", "설치 희망일을 내일 이후로 골라 주세요.");
        }
        if (installRequest != null && installRequest.length() > 200) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "installRequest", "요청 사항은 200자까지 쓸 수 있습니다.");
        }
        var receipt = receipt();
        if (receipt.isPresent() && !receipt.get().accepts(trim(cashReceiptNumber))) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "cashReceiptNumber",
                    "현금영수증 " + receipt.get().numberLabel() + "를 숫자로 입력해 주세요.");
        }
        if (consentNeeded && !agree) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "agree", "쇼핑몰 이용약관과 개인정보 수집·이용에 동의해 주세요.");
        }
    }

    private static void require(String value, int max, String field, String message) {
        if (value == null || value.isEmpty() || value.length() > max) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, field, message);
        }
    }

    static String trim(String value) {
        return value == null ? null : value.strip();
    }

    static String blankToNull(String value) {
        var trimmed = trim(value);
        return trimmed == null || trimmed.isEmpty() ? null : trimmed;
    }
}
