package com.javaboard.shop.dto;

import java.time.Instant;
import java.util.List;

/**
 * A 반품·교환·취소 request as the member and the shop's administrators read it: its products ("SSD 1TB × 1"), the
 * amounts (상품, 반품 배송비, 예상 환불, 환불한 금액), the pickup and the refusal reason. {@code account}: the refund
 * account is still kept (administrators open it through 계좌 보기).
 */
public record ReturnView(Long id, String kind, String kindLabel, String reasonLabel, boolean memberPays, String detail,
                         String status, String statusLabel, boolean open, List<String> items, long goods,
                         long returnShipping, long expectedRefund, Long refundAmount, String rejectReason,
                         String carrierName, String invoice, Instant createdAt, boolean account) {
}
