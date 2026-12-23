package com.javaboard.shop.dto;

import java.time.Instant;

import com.javaboard.shop.domain.ShopOrder;
import com.javaboard.shop.domain.ShopOrderItem;
import java.time.LocalDate;
import java.util.List;

/**
 * One order with its recipient, for the administrators' "보기" dialog. Opening it is audited (SHOP_ORDER_VIEW): the
 * list shows only the depositor's name. {@code payment}: a card order's approved payment (none otherwise).
 */
public record AdminOrderView(Long id, String status, String statusLabel, String depositorName, String recipientName,
                             String phone, String postcode, String address1, String address2, LocalDate installDate,
                             String installRequest, long goodsTotal, long installTotal, long shippingTotal,
                             long extraShipping, String extraShippingRegion, long discountTotal, long total,
                             List<Line> items, boolean deliverable, boolean installation, Delivery delivery,
                             List<OrderEventLine> history, String cashReceipt, String cashReceiptNumber,
                             Instant cashReceiptIssuedAt, List<ReturnView> returns, boolean card,
                             PaymentInfo payment, Instant maskedAt) {

    /** A product of the order; {@code unsent}: no parcel yet and not installed (the 발송 추가 dialog offers it). */
    public record Line(Long id, String productName, long price, boolean install, long installFee, int quantity,
                       Long shipmentId, boolean unsent) {
    }

    public static AdminOrderView of(ShopOrder order, List<ShopOrderItem> items, Delivery delivery,
                                    List<OrderEventLine> history, List<ReturnView> returns, PaymentInfo payment) {
        return new AdminOrderView(order.getId(), order.getStatus().name(), order.statusLabel(),
                order.getDepositorName(), order.getRecipientName(), order.getPhone(), order.getPostcode(),
                order.getAddress1(), order.getAddress2(), order.getInstallDate(), order.getInstallRequest(),
                order.getGoodsTotal(), order.getInstallTotal(), order.getShippingTotal(), order.getExtraShipping(),
                order.getExtraShippingRegion(), order.getDiscountTotal(), order.getTotal(),
                items.stream().map(item -> new Line(item.getId(), item.getProductName(), item.getUnitPrice(),
                        item.isInstall(), item.getInstallFee(), item.getQuantity(), item.getShipmentId(), item.unsent()))
                        .toList(), order.deliverable(), order.hasInstallation(), delivery, history,
                order.getCashReceipt() == null ? null : order.getCashReceipt().label(), order.getCashReceiptNumber(),
                order.getCashReceiptIssuedAt(), returns, order.card(), payment, order.getMaskedAt());
    }
}
