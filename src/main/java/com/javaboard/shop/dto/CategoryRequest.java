package com.javaboard.shop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank(message = "분류 이름을 입력해 주세요.") @Size(max = 50, message = "분류 이름은 50자까지입니다.") String name) {
}
