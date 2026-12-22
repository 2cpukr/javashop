package com.javaboard.shop.dto;

import com.javaboard.shop.domain.ShopOrder;
import com.javaboard.shop.domain.ShopOrderItem;
import java.time.LocalDate;
import java.util.List;

/**
 * One order with its recipient, for the administrators' "보기" dialog. Opening it is audited (SHOP_ORDER_VIEW): the
 * list shows only the depositor's name.
 */
public record AdminOrderView(Long id, String status, String statusLabel, String depositorName, String recipientName,
                             String phone, String postcode, String address1, String address2, LocalDate installDate,
                             String installRequest, long goodsTotal, long installTotal, long shippingTotal,
                             long extraShipping, String extraShippingRegion, long discountTotal, long total,
                             List<Line> items) {

    public record Line(String productName, long price, boolean install, long installFee, int quantity) {
    }

    public static AdminOrderView of(ShopOrder order, List<ShopOrderItem> items) {
        return new AdminOrderView(order.getId(), order.getStatus().name(), order.getStatus().label(),
                order.getDepositorName(), order.getRecipientName(), order.getPhone(), order.getPostcode(),
                order.getAddress1(), order.getAddress2(), order.getInstallDate(), order.getInstallRequest(),
                order.getGoodsTotal(), order.getInstallTotal(), order.getShippingTotal(), order.getExtraShipping(),
                order.getExtraShippingRegion(), order.getDiscountTotal(), order.getTotal(),
                items.stream().map(item -> new Line(item.getProductName(), item.getUnitPrice(), item.isInstall(),
                        item.getInstallFee(), item.getQuantity())).toList());
    }
}
