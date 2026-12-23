package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.CouponSource;
import com.javaboard.shop.domain.ShopCoupon;
import com.javaboard.shop.domain.ShopMemberCoupon;
import com.javaboard.shop.dto.CouponBox;
import com.javaboard.shop.dto.UsableCoupon;
import com.javaboard.shop.dto.ZoneCoupon;
import com.javaboard.shop.repository.ShopCouponRepository;
import com.javaboard.shop.repository.ShopMemberCouponRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * A member's coupons: the ones they can use now (their own, and those issued to every member), the coupon zone and
 * taking one there, using coupons on an order and getting them back when it is canceled.
 */
@Service
@Transactional
public class ShopMemberCoupons {

    /** Past coupons the coupon box shows. */
    static final int PAST_SHOWN = 50;

    private final ShopCouponRepository coupons;
    private final ShopMemberCouponRepository memberCoupons;
    private final CouponTargets targets;
    private final OrderSupport support;

    public ShopMemberCoupons(ShopCouponRepository coupons, ShopMemberCouponRepository memberCoupons,
                             CouponTargets targets, OrderSupport support) {
        this.coupons = coupons;
        this.memberCoupons = memberCoupons;
        this.targets = targets;
        this.support = support;
    }

    public LocalDate today() {
        return LocalDate.now(support.timeZone().zone());
    }

    /** Coupon id to {how many members got it, how many used it}. */
    @Transactional(readOnly = true)
    public Map<Long, long[]> counts(List<Long> couponIds) {
        var counts = new HashMap<Long, long[]>();
        if (!couponIds.isEmpty()) {
            for (var row : memberCoupons.countByCoupon(couponIds)) {
                counts.put((Long) row[0], new long[]{((Number) row[1]).longValue(), ((Number) row[2]).longValue()});
            }
        }
        return counts;
    }

    /** The coupons the member can use today, the soonest to end first. */
    @Transactional(readOnly = true)
    public List<UsableCoupon> usable(Long userId) {
        var today = today();
        var rows = memberCoupons.findByUserIdOrderByIdDesc(userId);
        var ends = new HashMap<Long, LocalDate>();
        rows.stream().filter(row -> row.usableOn(today)).forEach(row -> ends.put(row.getCouponId(), row.getEndsOn()));
        var had = rows.stream().map(ShopMemberCoupon::getCouponId).collect(Collectors.toSet());
        var usable = new ArrayList<ShopCoupon>(ends.isEmpty() ? List.of() : coupons.findLive(ends.keySet()));
        for (var coupon : coupons.findOpenForEveryone(today)) {
            if (!had.contains(coupon.getId())) {
                ends.put(coupon.getId(), coupon.getEndsOn());
                usable.add(coupon);
            }
        }
        return targets.usable(usable, coupon -> ends.get(coupon.getId()));
    }

    /** The member's coupon box: what they can use, and the last coupons they used or let end. */
    @Transactional(readOnly = true)
    public CouponBox box(Long userId) {
        var today = today();
        var past = memberCoupons.findByUserIdOrderByIdDesc(userId).stream().filter(row -> !row.usableOn(today))
                .limit(PAST_SHOWN).toList();
        var pastCoupons = past.isEmpty() ? Map.<Long, ShopCoupon>of()
                : coupons.findAllById(past.stream().map(ShopMemberCoupon::getCouponId).toList()).stream()
                .collect(Collectors.toMap(ShopCoupon::getId, Function.identity()));
        var names = targets.names(pastCoupons.values());
        var gone = new ArrayList<CouponBox.Past>();
        for (var row : past) {
            var coupon = pastCoupons.get(row.getCouponId());
            if (coupon != null) {
                gone.add(new CouponBox.Past(coupon.getName(), names.getOrDefault(coupon.getId(), ""),
                        coupon.discount().label(), coupon.discount().shortLabel(), row.getEndsOn(), row.getOrderId() != null,
                        row.getDiscount()));
            }
        }
        return new CouponBox(usable(userId), gone);
    }

    /** The coupon zone today, each marked when the member (if signed in) already took it. */
    @Transactional(readOnly = true)
    public List<ZoneCoupon> zone(Long userId) {
        var open = coupons.findZone(today());
        if (open.isEmpty()) {
            return List.of();
        }
        var taken = userId == null ? Set.<Long>of()
                : new HashSet<>(memberCoupons.findTaken(userId, open.stream().map(ShopCoupon::getId).toList()));
        var names = targets.names(open);
        return open.stream().map(coupon -> ZoneCoupon.of(coupon, names.get(coupon.getId()), taken.contains(coupon.getId())))
                .toList();
    }

    /** Takes a coupon of the zone into the member's coupon box, usable from today for its days. */
    public void take(Long userId, Long couponId) {
        var member = support.members().requireActive(userId);
        var today = today();
        var coupon = coupons.findByIdAndDeletedAtIsNull(couponId)
                .filter(found -> found.getSource() == CouponSource.ZONE && found.openOn(today))
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "받을 수 있는 쿠폰이 아닙니다."));
        if (memberCoupons.findByCouponIdAndUserId(couponId, userId).isPresent()) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 받은 쿠폰입니다.");
        }
        memberCoupons.save(new ShopMemberCoupon(couponId, userId, today, lastDay(today, coupon.getValidDays())));
        support.audit().recordMemberAction(ShopAuditAction.SHOP_COUPON_TAKE, member, "coupon=" + couponId);
    }

    /** Puts a coupon issued to one member in their box for its dates, or moves the dates of it while unused. */
    void issueTo(ShopCoupon coupon) {
        memberCoupons.findByCouponIdAndUserId(coupon.getId(), coupon.getUserId()).ifPresentOrElse(row -> {
            if (row.getOrderId() == null) {
                row.movePeriod(coupon.getStartsOn(), coupon.getEndsOn());
            }
        }, () -> memberCoupons.save(new ShopMemberCoupon(coupon.getId(), coupon.getUserId(), coupon.getStartsOn(),
                coupon.getEndsOn())));
    }

    /** Puts a coupon in a member's box from today for its days (the sign-up coupon); nothing if they have it. */
    public void give(Long userId, ShopCoupon coupon) {
        if (memberCoupons.findByCouponIdAndUserId(coupon.getId(), userId).isEmpty()) {
            var today = today();
            memberCoupons.save(new ShopMemberCoupon(coupon.getId(), userId, today, lastDay(today, coupon.getValidDays())));
        }
    }

    /** Marks the coupons used on the order with what each took off; refuses one no longer usable. */
    void useOn(Long userId, Long orderId, Map<Long, Long> applied) {
        var today = today();
        for (var entry : applied.entrySet()) {
            var couponId = entry.getKey();
            if (memberCoupons.findByCouponIdAndUserId(couponId, userId).isEmpty()) {
                everyone(couponId, userId);
            }
            if (memberCoupons.useOnce(couponId, userId, orderId, entry.getValue(), today) != 1) {
                throw alreadyUsed();
            }
        }
    }

    /** Gives back the coupons of a canceled order. */
    void giveBack(Long orderId) {
        memberCoupons.findByOrderId(orderId).forEach(row -> row.use(null, 0));
    }

    /** The member's row of a coupon issued to everyone, made when they first use it. */
    private void everyone(Long couponId, Long userId) {
        var coupon = coupons.findByIdAndDeletedAtIsNull(couponId)
                .filter(found -> found.getSource() == CouponSource.ISSUE && found.getUserId() == null)
                .orElseThrow(() -> new BusinessException(HttpStatus.CONFLICT, "coupons", "쓸 수 없는 쿠폰입니다."));
        try {
            memberCoupons.saveAndFlush(new ShopMemberCoupon(couponId, userId, coupon.getStartsOn(), coupon.getEndsOn()));
        } catch (DataIntegrityViolationException another) {
            // Another order of the member, sent at the same moment, made the row first.
            throw alreadyUsed();
        }
    }

    private static BusinessException alreadyUsed() {
        return new BusinessException(HttpStatus.CONFLICT, "coupons", "이미 쓴 쿠폰이 있습니다. 주문서를 새로 고쳐 주세요.");
    }

    private static LocalDate lastDay(LocalDate today, Integer days) {
        return today.plusDays(Math.max(days == null ? 1 : days, 1) - 1L);
    }
}
