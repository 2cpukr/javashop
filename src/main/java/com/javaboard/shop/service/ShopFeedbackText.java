package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import org.springframework.http.HttpStatus;

/** The text of a review, question, answer or reply: trimmed, 1,000 letters at most. */
final class ShopFeedbackText {

    static final int MAX = 1000;

    private ShopFeedbackText() {
    }

    /** Required text ({@code field} names the form field for the error). */
    static String require(String text, String field, String what) {
        var value = optional(text, field, what);
        if (value == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, field, what + "을 써 주세요.");
        }
        return value;
    }

    /** Text or null when blank. */
    static String optional(String text, String field, String what) {
        if (text == null || text.isBlank()) {
            return null;
        }
        var value = text.strip();
        if (value.length() > MAX) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, field, what + "은 " + MAX + "자까지 쓸 수 있습니다.");
        }
        return value;
    }
}
