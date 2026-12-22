package com.javaboard.shop.dto;

import com.javaboard.shop.domain.ShopOrder;
import com.javaboard.shop.domain.ShopOrderItem;

import java.util.List;

/** An order with its lines, for "내 주문" and the page after ordering. */
public record OrderView(ShopOrder order, List<ShopOrderItem> items) {

    /** "1U 랙 서버 외 1건". */
    public String title() {
        return titleOf(items);
    }

    /** "1U 랙 서버 외 1건" of any of an order's lines. */
    public static String titleOf(List<ShopOrderItem> items) {
        if (items.isEmpty()) {
            return "";
        }
        var first = items.getFirst().getProductName();
        return items.size() == 1 ? first : first + " 외 " + (items.size() - 1) + "건";
    }
}
