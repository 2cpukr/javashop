package com.javaboard.shop.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * An order as the app reads it; {@code cashReceipt} is the 현금영수증 asked for (CashReceipt name, null: none) and
 * {@code cashReceiptIssued} whether the shop issued it; {@code paymentMethod} BANK_TRANSFER or CARD (a card order
 * waiting for its payment is paid on the web page /shop/orders/{id}/pay); {@code maskedAt}: when the recipient was
 * masked after the shop's keeping days (the phone and address are then empty).
 */
public record OrderResponse(Long id, String status, String statusLabel, String title, Instant createdAt, long goodsTotal,
                            long installTotal, long shippingTotal, long extraShipping,
                            String extraShippingRegion, long discountTotal, long total, Instant depositDueAt, String depositorName,
                            String recipientName, String phone, String postcode, String address1, String address2,
                            LocalDate installDate, String installRequest, boolean cancelable, List<Line> items,
                            String cashReceipt, boolean cashReceiptIssued, String paymentMethod,
                            Instant maskedAt) {

    public record Line(Long productId, String name, long unitPrice, boolean install, long installFee, int quantity) {
    }

    public static OrderResponse of(OrderView view) {
        var order = view.order();
        return new OrderResponse(order.getId(), order.getStatus().name(), order.statusLabel(), view.title(),
                order.getCreatedAt(), order.getGoodsTotal(), order.getInstallTotal(), order.getShippingTotal(),
                order.getExtraShipping(), order.getExtraShippingRegion(), order.getDiscountTotal(), order.getTotal(), order.getDepositDueAt(), order.getDepositorName(), order.getRecipientName(),
                order.getPhone(), order.getPostcode(), order.getAddress1(), order.getAddress2(), order.getInstallDate(),
                order.getInstallRequest(), order.cancelable(),
                view.items().stream().map(item -> new Line(item.getProductId(), item.getProductName(), item.getUnitPrice(),
                        item.isInstall(), item.getInstallFee(), item.getQuantity())).toList(),
                order.getCashReceipt() == null ? null : order.getCashReceipt().name(), order.getCashReceiptIssuedAt() != null,
                order.getPaymentMethod().name(), order.getMaskedAt());
    }
}
