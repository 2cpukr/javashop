package com.javaboard.shop.dto;

import com.javaboard.shop.domain.CouponDiscount;
import com.javaboard.shop.domain.CouponKind;

import java.time.LocalDate;

/** A coupon a member can use now: its id, name, kind (with its product or category), discount and last day. */
public record UsableCoupon(Long id, String name, CouponKind kind, Long targetId, String targetName,
                           CouponDiscount discount, LocalDate endsOn) {

    /** "10% (최대 50,000원)", "배송비 3,000원". */
    public String discountLabel() {
        return discount.label();
    }

    public String discountShort() {
        return discount.shortLabel();
    }

    /** "30,000원 이상 주문 · 최대 50,000원", or empty. */
    public String terms() {
        return discount.terms();
    }

    /** "1U 랙 서버", "주문 금액", "배송비". */
    public String appliesTo() {
        return kind.appliesTo(targetName);
    }

    /** "30,000원 이상 주문" or empty. */
    public String condition() {
        return discount.condition();
    }

    /** Whether it may be used on a cart line of that product and category. */
    public boolean fits(CartLine line) {
        return switch (kind) {
            case PRODUCT -> targetId != null && targetId.equals(line.productId());
            case CATEGORY -> targetId != null && targetId.equals(line.categoryId());
            default -> false;
        };
    }
}
