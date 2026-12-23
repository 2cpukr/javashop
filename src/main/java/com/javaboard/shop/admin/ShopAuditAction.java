package com.javaboard.shop.admin;

import java.util.Arrays;
import java.util.Optional;

/**
 * What the shop's own log ({@code shop_audit_logs}, never javaboard's audit logs) records: how long it is kept, who
 * does it (of what is handed over, when nobody else is known), how the log screen calls it and the kind of record it is
 * about. The name is stored (60 characters at most). Details never hold personal data.
 */
public enum ShopAuditAction {
    SHOP_ORDER_PLACE(ShopLogKind.COMMERCE, ShopActor.MEMBER, "주문하기", "주문"),
    SHOP_ORDER_CANCEL(ShopLogKind.COMMERCE, ShopActor.MEMBER, "주문 취소(회원)", "주문"),
    SHOP_ORDER_EXPIRE(ShopLogKind.COMMERCE, ShopActor.SYSTEM, "입금 기한 지나 취소", "주문"),
    SHOP_ORDER_VIEW(ShopLogKind.SECURITY, ShopActor.ADMIN, "받는 분 정보 보기", "주문"),
    SHOP_ORDER_STATUS(ShopLogKind.COMMERCE, ShopActor.ADMIN, "주문 상태 바꾸기", "주문"),
    SHOP_ORDER_ADMIN_CANCEL(ShopLogKind.COMMERCE, ShopActor.ADMIN, "주문 취소(관리자)", "주문"),
    SHOP_PRODUCT_CREATE(ShopLogKind.GENERAL, ShopActor.ADMIN, "상품 추가", "상품"),
    SHOP_PRODUCT_UPDATE(ShopLogKind.GENERAL, ShopActor.ADMIN, "상품 고치기", "상품"),
    SHOP_CATEGORY_CREATE(ShopLogKind.GENERAL, ShopActor.ADMIN, "분류 추가", "분류"),
    SHOP_CATEGORY_UPDATE(ShopLogKind.GENERAL, ShopActor.ADMIN, "분류 고치기", "분류"),
    SHOP_CATEGORY_PLACE(ShopLogKind.GENERAL, ShopActor.ADMIN, "분류 순서 바꾸기", "분류"),
    SHOP_CATEGORY_DELETE(ShopLogKind.GENERAL, ShopActor.ADMIN, "분류 지우기", "분류"),
    SHOP_SETTINGS_UPDATE(ShopLogKind.SECURITY, ShopActor.ADMIN, "쇼핑몰 설정 바꾸기", "설정"),
    SHOP_COUPON_CREATE(ShopLogKind.GENERAL, ShopActor.ADMIN, "쿠폰 만들기", "쿠폰"),
    SHOP_COUPON_UPDATE(ShopLogKind.GENERAL, ShopActor.ADMIN, "쿠폰 고치기", "쿠폰"),
    SHOP_COUPON_DELETE(ShopLogKind.GENERAL, ShopActor.ADMIN, "쿠폰 지우기", "쿠폰"),
    SHOP_SHIPPING_REGION_CREATE(ShopLogKind.GENERAL, ShopActor.ADMIN, "추가 배송비 지역 추가", "배송비 지역"),
    SHOP_SHIPPING_REGION_UPDATE(ShopLogKind.GENERAL, ShopActor.ADMIN, "추가 배송비 지역 고치기", "배송비 지역"),
    SHOP_SHIPPING_REGION_DELETE(ShopLogKind.GENERAL, ShopActor.ADMIN, "추가 배송비 지역 지우기", "배송비 지역"),
    SHOP_COUPON_TAKE(ShopLogKind.GENERAL, ShopActor.MEMBER, "쿠폰 받기", "쿠폰"),
    SHOP_SHIPMENT_CREATE(ShopLogKind.COMMERCE, ShopActor.ADMIN, "발송 추가", "주문"),
    SHOP_SHIPMENT_UPDATE(ShopLogKind.COMMERCE, ShopActor.ADMIN, "송장 고치기", "주문"),
    SHOP_SHIPMENT_DELIVERED(ShopLogKind.COMMERCE, ShopActor.ADMIN, "배송 완료", "주문"),
    SHOP_INSTALL_VISIT(ShopLogKind.COMMERCE, ShopActor.ADMIN, "설치 일정 정하기", "주문"),
    SHOP_INSTALL_DONE(ShopLogKind.COMMERCE, ShopActor.ADMIN, "설치 끝", "주문"),
    SHOP_CARRIER_CREATE(ShopLogKind.GENERAL, ShopActor.ADMIN, "택배사 추가", "택배사"),
    SHOP_CARRIER_UPDATE(ShopLogKind.GENERAL, ShopActor.ADMIN, "택배사 고치기", "택배사"),
    SHOP_CARRIER_PLACE(ShopLogKind.GENERAL, ShopActor.ADMIN, "택배사 순서 바꾸기", "택배사"),
    SHOP_CARRIER_DELETE(ShopLogKind.GENERAL, ShopActor.ADMIN, "택배사 지우기", "택배사"),
    SHOP_CASH_RECEIPT_ISSUED(ShopLogKind.COMMERCE, ShopActor.ADMIN, "현금영수증 발행 표시", "주문"),
    SHOP_RETURN_REQUEST(ShopLogKind.COMMERCE, ShopActor.MEMBER, "반품·교환·취소 신청", "주문"),
    SHOP_RETURN_ACCEPT(ShopLogKind.COMMERCE, ShopActor.ADMIN, "반품·교환 받기", "반품·교환"),
    SHOP_RETURN_REJECT(ShopLogKind.COMMERCE, ShopActor.ADMIN, "반품·교환 거절", "반품·교환"),
    SHOP_RETURN_ARRIVED(ShopLogKind.COMMERCE, ShopActor.ADMIN, "반품 도착 확인", "반품·교환"),
    SHOP_RETURN_REFUND(ShopLogKind.COMMERCE, ShopActor.ADMIN, "환불 완료", "반품·교환"),
    SHOP_RETURN_EXCHANGED(ShopLogKind.COMMERCE, ShopActor.ADMIN, "교환 끝", "반품·교환"),
    SHOP_REFUND_ACCOUNT_VIEW(ShopLogKind.SECURITY, ShopActor.ADMIN, "환불 계좌 보기", "반품·교환"),
    SHOP_ORDER_CARD_PAY(ShopLogKind.COMMERCE, ShopActor.MEMBER, "카드 결제", "주문"),
    SHOP_ORDER_CARD_CANCEL(ShopLogKind.COMMERCE, ShopActor.ADMIN, "카드 결제 취소", "주문"),
    SHOP_ORDER_MASK(ShopLogKind.COMMERCE, ShopActor.SYSTEM, "받는 분 정보 가리기", "주문"),
    SHOP_ORDER_DELETE(ShopLogKind.COMMERCE, ShopActor.SYSTEM, "7년 지난 주문 지우기", "주문"),
    SHOP_REVIEW_WRITE(ShopLogKind.GENERAL, ShopActor.MEMBER, "후기 쓰기", "후기"),
    SHOP_REVIEW_DELETE(ShopLogKind.GENERAL, ShopActor.MEMBER, "후기 지우기", "후기"),
    SHOP_QUESTION_ASK(ShopLogKind.COMMERCE, ShopActor.MEMBER, "상품 문의", "문의"),
    SHOP_REVIEW_REPLY(ShopLogKind.GENERAL, ShopActor.ADMIN, "후기 답변", "후기"),
    SHOP_REVIEW_HIDE(ShopLogKind.GENERAL, ShopActor.ADMIN, "후기 숨기기·보이기", "후기"),
    SHOP_QUESTION_ANSWER(ShopLogKind.COMMERCE, ShopActor.ADMIN, "문의 답변", "문의"),
    SHOP_QUESTION_HIDE(ShopLogKind.COMMERCE, ShopActor.ADMIN, "문의 숨기기·보이기", "문의"),
    SHOP_LOG_VIEW(ShopLogKind.SECURITY, ShopActor.ADMIN, "로그의 회원 정보 보기", "로그", true),
    // The site's matter, seen by a super administrator only (system): alerts told at once ({@code ShopAlerts}) and
    // what javaboard hands over about the shop's addresses and jobs ({@code ShopModuleLogs}).
    SHOP_ALERT(ShopLogKind.SECURITY, ShopActor.SYSTEM, "알림", true),
    SHOP_SIGN_IN(ShopLogKind.SECURITY, ShopActor.ADMIN, "쇼핑몰 관리 로그인", true),
    SHOP_SIGN_IN_FAILED(ShopLogKind.SECURITY, ShopActor.VISITOR, "쇼핑몰 관리 로그인 실패", true),
    SHOP_REFUSED(ShopLogKind.SECURITY, ShopActor.VISITOR, "권한 없는 접근 거절", true),
    SHOP_RATE_LIMIT(ShopLogKind.SECURITY, ShopActor.VISITOR, "요청 한도 넘음", true),
    SHOP_NOT_FOUND(ShopLogKind.SECURITY, ShopActor.VISITOR, "없는 주소 (404)", true),
    SHOP_SERVER_ERROR(ShopLogKind.GENERAL, ShopActor.VISITOR, "서버 오류", true),
    SHOP_SLOW_QUERY(ShopLogKind.GENERAL, ShopActor.SYSTEM, "느린 쿼리", true),
    SHOP_JOB_FAILED(ShopLogKind.GENERAL, ShopActor.SYSTEM, "예약 작업 실패", true);

    private final ShopLogKind kind;
    private final ShopActor actor;
    private final String label;
    private final String target;
    private final boolean system;

    ShopAuditAction(ShopLogKind kind, ShopActor actor, String label, String target) {
        this(kind, actor, label, target, false);
    }

    ShopAuditAction(ShopLogKind kind, ShopActor actor, String label, boolean system) {
        this(kind, actor, label, "", system);
    }

    ShopAuditAction(ShopLogKind kind, ShopActor actor, String label, String target, boolean system) {
        this.kind = kind;
        this.actor = actor;
        this.label = label;
        this.target = target;
        this.system = system;
    }

    public ShopLogKind kind() { return kind; }
    public ShopActor actor() { return actor; }
    public String label() { return label; }
    public String target() { return target; }

    /**
     * Not part of running the shop, which is what a super administrator hands to the shop's administrators: only a super
     * administrator sees it.
     */
    public boolean system() { return system; }

    /** The action of a stored name or a request parameter; empty for one not known (any more). */
    public static Optional<ShopAuditAction> find(String name) {
        return Arrays.stream(values()).filter(action -> action.name().equals(name)).findFirst();
    }
}
