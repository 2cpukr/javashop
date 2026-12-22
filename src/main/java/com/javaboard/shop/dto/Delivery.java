package com.javaboard.shop.dto;

import com.javaboard.shop.domain.ShopOrder;
import com.javaboard.shop.domain.ShopOrderItem;
import com.javaboard.shop.domain.ShopShipment;

import java.time.LocalDate;
import java.util.List;

/**
 * How an order is being sent (배송·설치): its parcels, its installation visit, and the products not sent yet. The same
 * for the administrators' dialog, the member's order page and the app.
 */
public record Delivery(List<Parcel> parcels, Visit visit, List<String> unsent) {

    /** A parcel: the carrier, the invoice, the carrier's tracking page (null: none), its products and if it arrived. */
    public record Parcel(Long id, String carrier, String invoice, String trackingLink, List<String> items,
                         List<Long> itemIds, boolean delivered) {
    }

    /** The installation visit (day null: not set yet), its products, and if the installation is done. */
    public record Visit(LocalDate day, String time, String technician, List<String> items, boolean installed) {

        /** "12-25 오전". */
        public String when() {
            if (day == null) {
                return "";
            }
            var date = String.format("%02d-%02d", day.getMonthValue(), day.getDayOfMonth());
            return time == null ? date : date + " " + time;
        }
    }

    public static Delivery of(ShopOrder order, List<ShopOrderItem> items, List<ShopShipment> shipments) {
        var parcels = shipments.stream().map(shipment -> {
            var in = items.stream().filter(item -> shipment.getId().equals(item.getShipmentId())).toList();
            return new Parcel(shipment.getId(), shipment.getCarrierName(), shipment.getInvoice(), shipment.trackingLink(),
                    in.stream().map(ShopOrderItem::label).toList(), in.stream().map(ShopOrderItem::getId).toList(),
                    shipment.getDeliveredAt() != null);
        }).toList();
        var installed = items.stream().filter(ShopOrderItem::isInstall).map(ShopOrderItem::label).toList();
        var visit = installed.isEmpty() ? null : new Visit(order.getVisitDate(), order.getVisitTime(),
                order.getTechnician(), installed, order.getInstalledAt() != null);
        return new Delivery(parcels, visit, items.stream().filter(ShopOrderItem::unsent).map(ShopOrderItem::label).toList());
    }

    /** "CJ대한통운 6012-3456-7890 외 1건", "설치 12-25 오전", "1개 남음": the orders list's 배송 column. */
    public List<String> summary() {
        var lines = new java.util.ArrayList<String>();
        if (!parcels.isEmpty()) {
            var first = parcels.getFirst();
            lines.add(first.carrier() + " " + first.invoice() + (parcels.size() > 1 ? " 외 " + (parcels.size() - 1) + "건" : ""));
        }
        var rest = new java.util.ArrayList<String>();
        if (visit != null && visit.day() != null) {
            rest.add("설치 " + visit.when() + (visit.installed() ? " 완료" : ""));
        }
        if (!parcels.isEmpty() && !unsent.isEmpty()) {
            rest.add(unsent.size() + "개 남음");
        }
        if (!rest.isEmpty()) {
            lines.add(String.join(" · ", rest));
        }
        return lines;
    }

    /** Some products were sent and some not yet (일부 발송). */
    public boolean partial() {
        return !parcels.isEmpty() && !unsent.isEmpty();
    }
}
