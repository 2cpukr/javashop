package com.javaboard.shop.service.pay;

import java.util.Map;

/** 토스페이먼츠 card company codes (issuerCode) as people read them; an unknown code is shown as it is. */
final class TossCardCompanies {

    private static final Map<String, String> NAMES = Map.ofEntries(
            Map.entry("3K", "기업BC"), Map.entry("46", "광주"), Map.entry("71", "롯데"), Map.entry("30", "KDB산업"),
            Map.entry("31", "BC"), Map.entry("51", "삼성"), Map.entry("38", "새마을"), Map.entry("41", "신한"),
            Map.entry("62", "신협"), Map.entry("36", "씨티"), Map.entry("33", "우리"), Map.entry("W1", "우리"),
            Map.entry("37", "우체국"), Map.entry("39", "저축"), Map.entry("35", "전북"), Map.entry("42", "제주"),
            Map.entry("15", "카카오뱅크"), Map.entry("3A", "케이뱅크"), Map.entry("24", "토스뱅크"),
            Map.entry("21", "하나"), Map.entry("61", "현대"), Map.entry("11", "KB국민"), Map.entry("91", "NH농협"),
            Map.entry("34", "수협"));

    private TossCardCompanies() {
    }

    static String name(String code) {
        return code == null ? null : NAMES.getOrDefault(code, code);
    }
}
