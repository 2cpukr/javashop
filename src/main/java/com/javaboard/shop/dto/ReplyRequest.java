package com.javaboard.shop.dto;

import jakarta.validation.constraints.Size;

/** The shop's answer to a question or reply to a review; blank takes it away. */
public record ReplyRequest(@Size(max = 1000, message = "답변은 1000자까지입니다.") String text) {
}
