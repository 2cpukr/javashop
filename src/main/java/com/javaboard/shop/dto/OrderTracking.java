package com.javaboard.shop.dto;

import com.javaboard.shop.domain.OrderStatus;

import java.util.List;

/** A member's order as it goes: its step ({@code card}: paid by card, so 결제 완료 rather than 입금 확인), how it is being sent, and its history. */
public record OrderTracking(OrderStatus status, boolean card, Delivery delivery, List<OrderEventLine> history) {

    /** The steps shown (주문 → 입금 확인 → 준비 → 배송·설치 → 완료); none for a canceled order. */
    @com.fasterxml.jackson.annotation.JsonProperty("steps")
    public List<Step> steps() {
        if (status == OrderStatus.CANCELED) {
            return List.of();
        }
        var all = List.of(OrderStatus.AWAITING_DEPOSIT, OrderStatus.PAID, OrderStatus.PREPARING, OrderStatus.SHIPPING,
                OrderStatus.DONE);
        var now = all.indexOf(status);
        return all.stream().map(step -> new Step(step == OrderStatus.AWAITING_DEPOSIT ? "주문"
                        : card && step == OrderStatus.PAID ? "결제 완료" : step.label(),
                all.indexOf(step) < now, step == status)).toList();
    }

    /** A step: its name, and whether it is behind or the current one. */
    public record Step(String label, boolean done, boolean current) {
    }
}
