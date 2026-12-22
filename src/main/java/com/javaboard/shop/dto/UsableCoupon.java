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

    /** "1U 랙 서버", "주문 금액", "배송비". */
    public String appliesTo() {
        return switch (kind) {
            case PRODUCT, CATEGORY -> targetName == null ? kind.label() : targetName;
            case ORDER -> "주문 금액";
            case SHIPPING -> "배송비";
            case INSTALL -> "설치비";
        };
    }

    /** "30,000원 이상 주문" or empty. */
    public String condition() {
        return discount.minOrder() == null ? "" : CouponDiscount.won(discount.minOrder()) + " 이상 주문";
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
