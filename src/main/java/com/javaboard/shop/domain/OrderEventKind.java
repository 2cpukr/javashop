package com.javaboard.shop.domain;

import java.time.LocalDate;

/**
 * What happened to an order, as the shop's administrators and the member read it. {@code detail} is what the event
 * keeps: a status name, "carrier invoice" + TAB + the products, the visit's "day" + TAB + "time" + TAB + "technician",
 * a request's kind (ReturnKind) + TAB + its products, pickup or refusal reason, or a refunded amount in won.
 */
public enum OrderEventKind {
    PLACED,
    STATUS,
    SHIPMENT,
    SHIPMENT_CHANGE,
    DELIVERED,
    VISIT,
    INSTALLED,
    CASH_RECEIPT,
    RETURN_REQUESTED,
    RETURN_ACCEPTED,
    RETURN_REJECTED,
    RETURN_ARRIVED,
    REFUNDED,
    EXCHANGED,
    CANCELED,
    EXPIRED,
    CARD_PAID,
    CARD_CANCELED,
    MASKED;

    /** EXPIRED's detail for a card order (its payment time passed, not a deposit's). */
    public static final String CARD = "CARD";

    public static final String SEPARATOR = "\t";

    /** The line in the administrators' history. */
    public String adminText(String detail) {
        var parts = parts(detail);
        return switch (this) {
            case PLACED -> CARD.equals(parts[0]) ? "주문 (결제 대기)" : "주문 (입금 대기)";
            case STATUS -> status(parts[0]).label();
            case SHIPMENT -> "발송: " + parts[0] + itemsOf(parts);
            case SHIPMENT_CHANGE -> "발송 고침: " + parts[0] + itemsOf(parts);
            case DELIVERED -> "배송 완료: " + parts[0];
            case VISIT -> "설치 일정: " + visit(parts) + (part(parts, 2).isEmpty() ? "" : ", 기사 " + parts[2]);
            case INSTALLED -> "설치 완료";
            case CASH_RECEIPT -> "현금영수증 발행";
            case RETURN_REQUESTED -> returnKind(parts[0]).label() + " 신청" + itemsOf(parts);
            case RETURN_ACCEPTED -> returnKind(parts[0]).label() + " 받기" + itemsOf(parts);
            case RETURN_REJECTED -> returnKind(parts[0]).label() + " 거절" + itemsOf(parts);
            case RETURN_ARRIVED -> returnKind(parts[0]).label() + " 상품 도착";
            case REFUNDED -> "환불 " + won(parts[0]);
            case EXCHANGED -> "교환 끝";
            case CANCELED -> "취소";
            case EXPIRED -> CARD.equals(parts[0]) ? "결제 시간이 지나 취소" : "입금 기한이 지나 취소";
            case CARD_PAID -> "카드 결제" + (parts[0].isEmpty() ? "" : " (" + parts[0] + ")");
            case CARD_CANCELED -> "카드 결제 취소 " + won(parts[0]);
            case MASKED -> "받는 분 정보 가림";
        };
    }

    /** The line in the member's history. */
    public String memberText(String detail) {
        var parts = parts(detail);
        return switch (this) {
            case PLACED -> "주문했어요";
            case STATUS -> switch (status(parts[0])) {
                case PAID -> "입금이 확인됐어요";
                case PREPARING -> "상품을 준비하고 있어요";
                case SHIPPING -> "보내기 시작했어요";
                case DONE -> "주문이 끝났어요";
                default -> status(parts[0]).label();
            };
            case SHIPMENT -> object(part(parts, 1).isEmpty() ? "상품" : parts[1]) + " 보냈어요 (" + carrier(parts[0]) + ")";
            case SHIPMENT_CHANGE -> "송장 번호가 바뀌었어요 (" + parts[0] + ")";
            case DELIVERED -> "배송이 끝났어요 (" + carrier(parts[0]) + ")";
            case VISIT -> "설치 기사 방문일이 " + toward(visit(parts)) + " 정해졌어요";
            case INSTALLED -> "설치가 끝났어요";
            case CASH_RECEIPT -> "현금영수증을 발행했어요";
            case RETURN_REQUESTED -> (part(parts, 1).isEmpty() ? "" : parts[1] + " ")
                    + object(returnKind(parts[0]).label()) + (returnKind(parts[0]) == ReturnKind.CANCEL ? " 요청했어요" : " 신청했어요");
            case RETURN_ACCEPTED -> returnKind(parts[0]).label() + " 신청이 접수됐어요"
                    + (part(parts, 1).isEmpty() ? "" : ". 회수 기사가 방문해요 (" + carrier(parts[1]) + ")");
            case RETURN_REJECTED -> returnKind(parts[0]).label() + " 신청을 받을 수 없어요" + (part(parts, 1).isEmpty() ? "" : ": " + parts[1]);
            case RETURN_ARRIVED -> "돌려보낸 상품이 도착했어요";
            case REFUNDED -> won(parts[0]) + "을 환불했어요";
            case EXCHANGED -> "교환 상품을 보냈어요";
            case CANCELED -> "주문이 취소됐어요";
            case EXPIRED -> CARD.equals(parts[0]) ? "결제하지 않아 주문이 취소됐어요" : "입금 기한이 지나 취소됐어요";
            case CARD_PAID -> "결제했어요";
            case CARD_CANCELED -> "카드 결제 " + won(parts[0]) + "을 취소했어요";
            case MASKED -> "보관 기간이 지나 받는 분 정보를 가렸어요";
        };
    }

    public static String join(String... parts) {
        return String.join(SEPARATOR, parts);
    }

    private static String[] parts(String detail) {
        return (detail == null ? "" : detail).split(SEPARATOR, -1);
    }

    private static String part(String[] parts, int index) {
        return parts.length > index ? parts[index] : "";
    }

    private static OrderStatus status(String name) {
        try {
            return OrderStatus.valueOf(name);
        } catch (IllegalArgumentException wrong) {
            return OrderStatus.SHIPPING;
        }
    }

    /** The word with 을 or 를 as Korean wants (both when the ending cannot be read). */
    static String object(String word) {
        var last = finalSound(word);
        return word + (last < 0 ? "을(를)" : last == 0 ? "를" : "을");
    }

    /** The word with 으로 or 로 ("오전으로", "14시로", "오후 3시로"). */
    static String toward(String word) {
        var last = finalSound(word);
        return word + (last < 0 ? "(으)로" : last == 0 || last == RIEUL ? "로" : "으로");
    }

    private static final int RIEUL = 8;
    /** How each digit is read ends: 영 일 이 삼 사 오 육 칠 팔 구. */
    private static final int[] DIGIT_FINALS = {21, RIEUL, 0, 16, 0, 0, 1, RIEUL, RIEUL, 0};

    /** The last sound's final consonant (0 for none), or -1 when the word does not end in Hangul, a digit or a capital. */
    private static int finalSound(String word) {
        var last = word.isEmpty() ? ' ' : word.charAt(word.length() - 1);
        if (last >= '0' && last <= '9') {
            return DIGIT_FINALS[last - '0'];
        }
        // A capital is read as its letter name (SSD 디, 1TB 비, HDMI 아이); only 엘 엠 엔 알 end in a consonant.
        if (last >= 'A' && last <= 'Z') {
            return switch (last) {
                case 'L', 'R' -> RIEUL;
                case 'M' -> 16;
                case 'N' -> 4;
                default -> 0;
            };
        }
        return last < '가' || last > '힣' ? -1 : (last - '가') % 28;
    }

    private static ReturnKind returnKind(String name) {
        try {
            return ReturnKind.valueOf(name);
        } catch (IllegalArgumentException wrong) {
            return ReturnKind.RETURN;
        }
    }

    private static String won(String amount) {
        try {
            return String.format("%,d원", Long.parseLong(amount));
        } catch (NumberFormatException wrong) {
            return amount;
        }
    }

    private static String itemsOf(String[] parts) {
        return part(parts, 1).isEmpty() ? "" : " · " + parts[1];
    }

    /** "CJ대한통운" of "CJ대한통운 6012-3456-7890" (the carrier name may have spaces; the invoice has none). */
    private static String carrier(String label) {
        var space = label.lastIndexOf(' ');
        return space > 0 ? label.substring(0, space) : label;
    }

    /** "12월 25일 오전". */
    private static String visit(String[] parts) {
        String day;
        try {
            var date = LocalDate.parse(parts[0]);
            day = date.getMonthValue() + "월 " + date.getDayOfMonth() + "일";
        } catch (RuntimeException wrong) {
            day = parts[0];
        }
        var time = part(parts, 1);
        return time.isEmpty() ? day : day + " " + time;
    }
}
