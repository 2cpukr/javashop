package com.javaboard.shop.admin;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * The shop's log by how long it is kept, in years, at least {@link #leastYears()} each (사용자 결정): the shop's own
 * upkeep; personal data opened and shop settings changed; and trade (orders, payments, delivery, returns, questions),
 * which the law asks to be kept for five years, and tax law counts from the filing date.
 */
public enum ShopLogKind {
    GENERAL("일반", 1, "상품·분류·쿠폰·택배사·배송비 지역을 바꾼 기록, 쿠폰 받기, 후기, 서버 오류·느린 쿼리·예약 작업 실패"),
    SECURITY("보안", 2, "받는 분 정보·환불 계좌·로그의 회원 정보를 본 기록, 쇼핑몰 설정을 바꾼 기록, 쇼핑몰 관리 로그인, 거절된 접근, 없는 주소, 알림"),
    COMMERCE("상거래", 6, "주문·결제·배송·설치·반품·교환·환불·현금영수증·상품 문의 기록");

    public static final int MOST_YEARS = 10;

    private final String label;
    private final int leastYears;
    private final String about;

    ShopLogKind(String label, int leastYears, String about) {
        this.label = label;
        this.leastYears = leastYears;
        this.about = about;
    }

    public String label() { return label; }
    /** The fewest years it may be kept, and how long it is until the shop sets another. */
    public int leastYears() { return leastYears; }
    public String about() { return about; }
    /** Its name in addresses, forms and settings. */
    public String key() { return name().toLowerCase(Locale.ROOT); }

    public static Optional<ShopLogKind> find(String key) {
        return Arrays.stream(values()).filter(kind -> kind.key().equals(key)).findFirst();
    }
}
