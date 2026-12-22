package com.javaboard.shop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** The installation visit as the order dialog sends it: the day, the time ("오전", "14시") and the technician. */
public record VisitRequest(
        @NotNull(message = "방문 날짜를 골라 주세요.") LocalDate day,
        @Size(max = 20, message = "시간은 20자까지입니다.") String time,
        @Size(max = 50, message = "기사 이름은 50자까지입니다.") String technician) {
}
