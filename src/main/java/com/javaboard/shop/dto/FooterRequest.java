package com.javaboard.shop.dto;

import jakarta.validation.constraints.Size;

/**
 * The shop footer's three boxes as the settings screen sends them: the top line's items, the links and the text lines
 * (the business details), each a line per item.
 */
public record FooterRequest(
        @Size(max = 1000, message = "맨 윗줄은 1000자까지입니다.") String top,
        @Size(max = 2000, message = "링크는 2000자까지입니다.") String links,
        @Size(max = 2000, message = "글자는 2000자까지입니다.") String text) {
}
