package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.member.MemberRegisteredEvent;
import com.javaboard.shop.domain.CouponDiscount;
import com.javaboard.shop.domain.CouponKind;
import com.javaboard.shop.domain.CouponSource;
import com.javaboard.shop.domain.ShopCoupon;
import com.javaboard.shop.dto.ShopSettingsRequest.SignupTerms;
import com.javaboard.shop.repository.ShopCouponRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 회원가입 쿠폰: an order coupon put in each new member's coupon box (쇼핑몰 설정). Changing its terms makes a new
 * coupon, so members keep the terms they got.
 */
@Service
public class ShopSignupCoupon {

    static final String NAME = "회원가입 축하 쿠폰";

    private final ShopSettings settings;
    private final ShopCouponRepository coupons;
    private final ShopMemberCoupons memberCoupons;

    public ShopSignupCoupon(ShopSettings settings, ShopCouponRepository coupons, ShopMemberCoupons memberCoupons) {
        this.settings = settings;
        this.coupons = coupons;
        this.memberCoupons = memberCoupons;
    }

    @Transactional(readOnly = true)
    public SignupTerms current() {
        var amount = settings.getLong(ShopSettings.SIGNUP_COUPON_AMOUNT);
        var minOrder = settings.getLong(ShopSettings.SIGNUP_COUPON_MIN_ORDER);
        var days = settings.getInt(ShopSettings.SIGNUP_COUPON_DAYS, 30);
        return new SignupTerms("true".equals(settings.get(ShopSettings.SIGNUP_COUPON, "false")),
                amount > 0 ? amount : 3000L, minOrder > 0 ? minOrder : null, days);
    }

    /** Saves the terms; true when they changed (a new coupon when it is on). */
    @Transactional
    public boolean save(SignupTerms terms) {
        if (terms.on() && (terms.amount() == null || terms.days() == null)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "signupAmount", "가입 쿠폰의 할인 금액과 쓸 수 있는 날을 입력해 주세요.");
        }
        var before = current();
        var after = terms.on() ? terms : new SignupTerms(false, before.amount(), before.minOrder(), before.days());
        if (after.equals(before) && (!after.on() || !settings.get(ShopSettings.SIGNUP_COUPON_ID, "").isEmpty())) {
            return false;
        }
        settings.set(ShopSettings.SIGNUP_COUPON, String.valueOf(after.on()));
        settings.set(ShopSettings.SIGNUP_COUPON_AMOUNT, String.valueOf(after.amount()));
        settings.set(ShopSettings.SIGNUP_COUPON_MIN_ORDER, after.minOrder() == null ? "" : String.valueOf(after.minOrder()));
        settings.set(ShopSettings.SIGNUP_COUPON_DAYS, String.valueOf(after.days()));
        if (after.on()) {
            var coupon = new ShopCoupon(CouponSource.SIGNUP, NAME, CouponKind.ORDER, null,
                    new CouponDiscount(false, after.amount(), null, 1, after.minOrder()));
            coupon.setValidDays(after.days());
            settings.set(ShopSettings.SIGNUP_COUPON_ID, String.valueOf(coupons.save(coupon).getId()));
        }
        return true;
    }

    /** Gives the new member the coupon, apart from the sign-up (a failure here never undoes the sign-up). */
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onRegistered(MemberRegisteredEvent event) {
        if (!current().on()) {
            return;
        }
        var id = settings.getLong(ShopSettings.SIGNUP_COUPON_ID);
        coupons.findByIdAndDeletedAtIsNull(id).ifPresent(coupon -> memberCoupons.give(event.userId(), coupon));
    }
}
