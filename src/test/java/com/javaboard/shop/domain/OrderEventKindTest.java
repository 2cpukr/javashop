package com.javaboard.shop.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** How the order history reads to the shop's staff and to the member. */
class OrderEventKindTest {

    @Test
    void particlesFollowTheLastSound() {
        assertThat(OrderEventKind.object("SSD 1TB")).isEqualTo("SSD 1TB를");
        assertThat(OrderEventKind.object("램 8GB DDR")).isEqualTo("램 8GB DDR을");
        assertThat(OrderEventKind.object("ssd")).isEqualTo("ssd을(를)");
        assertThat(OrderEventKind.object("서버")).isEqualTo("서버를");
        assertThat(OrderEventKind.object("램 × 2")).isEqualTo("램 × 2를");
        assertThat(OrderEventKind.object("SSD × 1")).isEqualTo("SSD × 1을");
        assertThat(OrderEventKind.toward("12월 25일 오전")).isEqualTo("12월 25일 오전으로");
        assertThat(OrderEventKind.toward("12월 25일 14시")).isEqualTo("12월 25일 14시로");
        assertThat(OrderEventKind.toward("12월 25일")).isEqualTo("12월 25일로");
        assertThat(OrderEventKind.toward("12월 25일 3pm")).isEqualTo("12월 25일 3pm(으)로");
    }

    @Test
    void staffAndMembersReadTheSameEventDifferently() {
        var shipped = OrderEventKind.join("CJ대한통운 6012-3456-7890", "SSD 1TB × 1");
        assertThat(OrderEventKind.SHIPMENT.adminText(shipped)).isEqualTo("발송: CJ대한통운 6012-3456-7890 · SSD 1TB × 1");
        assertThat(OrderEventKind.SHIPMENT.memberText(shipped)).isEqualTo("SSD 1TB × 1을 보냈어요 (CJ대한통운)");
        var visit = OrderEventKind.join("2026-12-25", "오전", "김설치");
        assertThat(OrderEventKind.VISIT.adminText(visit)).isEqualTo("설치 일정: 12월 25일 오전, 기사 김설치");
        assertThat(OrderEventKind.VISIT.memberText(visit)).isEqualTo("설치 기사 방문일이 12월 25일 오전으로 정해졌어요");
        assertThat(OrderEventKind.STATUS.memberText("PAID")).isEqualTo("입금이 확인됐어요");
        assertThat(OrderEventKind.DELIVERED.memberText("한진 택배 123")).isEqualTo("배송이 끝났어요 (한진 택배)");
    }
}
