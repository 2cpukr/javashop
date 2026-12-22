package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.service.member.MemberRecords;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.CouponDiscount;
import com.javaboard.shop.domain.CouponKind;
import com.javaboard.shop.domain.CouponSource;
import com.javaboard.shop.domain.ShopCoupon;
import com.javaboard.shop.dto.AdminCouponRow;
import com.javaboard.shop.dto.CouponRequest;
import com.javaboard.shop.repository.ShopCouponRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * The coupons screen: coupons issued to one member or every member (발행한 쿠폰, with the sign-up coupons) and the
 * coupon zone, made, changed and deleted by the shop's administrators. Each change is audited without its content.
 */
@Service
@Transactional
public class ShopCouponAdmin {

    static final int PAGE_SIZE = 30;
    private static final Set<Integer> ROUND_UNITS = Set.of(1, 10, 100, 1000);

    private final ShopCouponRepository coupons;
    private final ShopMemberCoupons memberCoupons;
    private final CouponTargets targets;
    private final MemberRecords members;
    private final ShopImages images;
    private final AuditRecorder audit;

    public ShopCouponAdmin(ShopCouponRepository coupons, ShopMemberCoupons memberCoupons, CouponTargets targets,
                           MemberRecords members, ShopImages images, AuditRecorder audit) {
        this.coupons = coupons;
        this.memberCoupons = memberCoupons;
        this.targets = targets;
        this.members = members;
        this.images = images;
        this.audit = audit;
    }

    /** A page of the zone ({@code zone}) or of the issued and sign-up coupons, of a name or member id like {@code q}. */
    @Transactional(readOnly = true)
    public Page<AdminCouponRow> list(boolean zone, String q, int page) {
        var query = q == null || q.isBlank() ? null : q.strip();
        var userId = query == null ? null : members.idOfUsername(query).orElse(null);
        var sources = zone ? List.of(CouponSource.ZONE) : List.of(CouponSource.ISSUE, CouponSource.SIGNUP);
        var found = coupons.findForAdmin(sources, query, userId, PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE));
        var ids = found.getContent().stream().map(ShopCoupon::getId).toList();
        var counts = memberCoupons.counts(ids);
        var names = targets.names(found.getContent());
        var usernames = members.usernames(found.getContent().stream().map(ShopCoupon::getUserId)
                .filter(java.util.Objects::nonNull).distinct().toList());
        var today = memberCoupons.today();
        return found.map(coupon -> row(coupon, names.get(coupon.getId()), usernames.get(coupon.getUserId()),
                counts.getOrDefault(coupon.getId(), new long[2]), today));
    }

    public Long create(CouponRequest request) {
        var source = source(request.source());
        var kind = kind(request.kind());
        var discount = discount(kind, request);
        var targetId = target(kind, request.targetId());
        var coupon = new ShopCoupon(source, request.name().strip(), kind, targetId, discount);
        if (source == CouponSource.ISSUE && request.username() != null && !request.username().isBlank()) {
            coupon.setUserId(members.idOfUsername(request.username().strip())
                    .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "username", "그런 아이디의 회원이 없습니다.")));
        }
        dates(coupon, source, request);
        coupon = coupons.save(coupon);
        picture(coupon, request);
        if (coupon.getUserId() != null) {
            memberCoupons.issueTo(coupon);
        }
        audit.recordAdminAction(ShopAuditAction.SHOP_COUPON_CREATE, String.valueOf(coupon.getId()));
        return coupon.getId();
    }

    /** Changes the name, dates, days and picture (the discount and who gets it stay). */
    public void update(Long id, CouponRequest request) {
        var coupon = find(id);
        if (coupon.getSource() == CouponSource.SIGNUP) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "가입 쿠폰은 쇼핑몰 설정에서 바꿉니다.");
        }
        coupon.rename(request.name().strip());
        dates(coupon, coupon.getSource(), request);
        picture(coupon, request);
        if (coupon.getUserId() != null) {
            memberCoupons.issueTo(coupon);
        }
        audit.recordAdminAction(ShopAuditAction.SHOP_COUPON_UPDATE, String.valueOf(id));
    }

    /** Deletes the coupon: members can no longer use or take it; orders that used it keep their discount. */
    public void delete(Long id) {
        var coupon = find(id);
        coupon.delete();
        images.keepForCoupon(id, null);
        audit.recordAdminAction(ShopAuditAction.SHOP_COUPON_DELETE, String.valueOf(id));
    }

    private static AdminCouponRow row(ShopCoupon coupon, String targetName, String username, long[] count,
                                      LocalDate today) {
        var discount = coupon.discount();
        String member;
        if (coupon.getSource() == CouponSource.SIGNUP) {
            member = "가입한 회원";
        } else if (coupon.getSource() == CouponSource.ZONE || coupon.getUserId() == null) {
            member = "전체 회원";
        } else {
            member = username == null ? "" : username;
        }
        String state;
        String color;
        if (coupon.getSource() == CouponSource.SIGNUP) {
            state = "가입 쿠폰";
            color = "slate";
        } else if (coupon.getUserId() != null && count[1] > 0) {
            state = "사용함";
            color = "slate";
        } else if (coupon.getStartsOn() != null && today.isBefore(coupon.getStartsOn())) {
            state = "시작 전";
            color = "sky";
        } else if (coupon.getEndsOn() != null && today.isAfter(coupon.getEndsOn())) {
            state = "끝남";
            color = "slate";
        } else {
            state = coupon.getSource() == CouponSource.ZONE ? "올려 둠" : "사용 중";
            color = "emerald";
        }
        return new AdminCouponRow(coupon.getId(), coupon.getSource().name(), coupon.getName(),
                coupon.getKind().label(), coupon.getKind().appliesTo(targetName), discount.label(),
                discount.minOrder() == null ? "" : CouponDiscount.won(discount.minOrder()) + " 이상 주문", member,
                coupon.getStartsOn(), coupon.getEndsOn(), coupon.getValidDays(), state, color,
                ShopImageStore.url(coupon.getImageName()), count[0], count[1]);
    }

    private ShopCoupon find(Long id) {
        return coupons.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "쿠폰을 찾을 수 없습니다."));
    }

    private static CouponSource source(String value) {
        if ("ZONE".equals(value)) {
            return CouponSource.ZONE;
        }
        if ("ISSUE".equals(value)) {
            return CouponSource.ISSUE;
        }
        throw new BusinessException(HttpStatus.BAD_REQUEST, "source", "발행이나 쿠폰존을 골라 주세요.");
    }

    private static CouponKind kind(String value) {
        for (var kind : CouponKind.values()) {
            if (kind.name().equals(value)) {
                return kind;
            }
        }
        throw new BusinessException(HttpStatus.BAD_REQUEST, "kind", "쿠폰 종류를 골라 주세요.");
    }

    private static CouponDiscount discount(CouponKind kind, CouponRequest request) {
        if (request.amount() == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "amount", "할인 금액이나 비율을 입력해 주세요.");
        }
        var rate = Boolean.TRUE.equals(request.rate());
        if (rate && kind == CouponKind.SHIPPING) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "rate", "배송비 할인은 금액으로만 정합니다.");
        }
        if (rate && request.amount() > 100) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "amount", "할인 비율은 100%까지입니다.");
        }
        var unit = request.roundUnit() == null ? 1 : request.roundUnit();
        if (!ROUND_UNITS.contains(unit)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "roundUnit", "버림 단위는 1·10·100·1000원 가운데 고릅니다.");
        }
        return new CouponDiscount(rate, request.amount(), rate ? request.maxDiscount() : null, rate ? unit : 1,
                request.minOrder());
    }

    private Long target(CouponKind kind, Long targetId) {
        return switch (kind) {
            case PRODUCT -> {
                if (targetId == null || !targets.productExists(targetId)) {
                    throw new BusinessException(HttpStatus.BAD_REQUEST, "targetId", "할인할 상품을 골라 주세요.");
                }
                yield targetId;
            }
            case CATEGORY -> {
                if (targetId == null || !targets.categoryExists(targetId)) {
                    throw new BusinessException(HttpStatus.BAD_REQUEST, "targetId", "할인할 분류를 골라 주세요.");
                }
                yield targetId;
            }
            default -> null;
        };
    }

    private static void dates(ShopCoupon coupon, CouponSource source, CouponRequest request) {
        if (request.startsOn() == null || request.endsOn() == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "startsOn", "시작일과 끝나는 날을 골라 주세요.");
        }
        if (request.endsOn().isBefore(request.startsOn())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "endsOn", "끝나는 날이 시작일보다 앞입니다.");
        }
        coupon.setPeriod(request.startsOn(), request.endsOn());
        if (source == CouponSource.ZONE) {
            if (request.validDays() == null) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "validDays", "받은 뒤 쓸 수 있는 날을 입력해 주세요.");
            }
            coupon.setValidDays(request.validDays());
        }
    }

    private void picture(ShopCoupon coupon, CouponRequest request) {
        if (coupon.getSource() != CouponSource.ZONE) {
            return;
        }
        if (request.imageId() != null) {
            coupon.setImageName(images.keepForCoupon(coupon.getId(), request.imageId()));
        } else if (Boolean.TRUE.equals(request.removeImage())) {
            images.keepForCoupon(coupon.getId(), null);
            coupon.setImageName(null);
        }
    }
}
