package com.javaboard.shop.service;

import com.javaboard.security.CurrentAdmin;
import com.javaboard.service.emergency.EmergencyAlerts;
import com.javaboard.service.emergency.SecurityAlert;
import com.javaboard.service.system.AdminAlerts;
import com.javaboard.shop.domain.ShopProduct;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Prices an administrator changes: the old and new ones go in the audit log, and a price falling to half or less of
 * what it was in the last {@link #WITHIN} is told at once (admin alert, and Telegram for those who receive 보안 경고).
 * With a stolen administrator account a product could otherwise be bought for next to nothing and put back unnoticed.
 */
@Component
public class ShopPriceWatch {

    public static final String KIND = "SHOP_PRICE_DROPPED";
    /** Several small steps down within this time count as one (remembered by this server only). */
    static final Duration WITHIN = Duration.ofHours(24);
    private static final int MAX_DETAIL = 300;
    private static final String LOWEST = "price";

    /** The product's price fell a lot; {@code what} says from what to what. */
    record Dropped(Long productId, String name, String what, String username) {
    }

    private record High(long price, Instant at) {
    }

    private final ShopProductOptions options;
    private final CurrentAdmin currentAdmin;
    private final ApplicationEventPublisher events;
    private final AdminAlerts alerts;
    private final EmergencyAlerts emergency;
    private final Map<String, High> highs = new ConcurrentHashMap<>();

    public ShopPriceWatch(ShopProductOptions options, CurrentAdmin currentAdmin, ApplicationEventPublisher events,
                          AdminAlerts alerts, EmergencyAlerts emergency) {
        this.options = options;
        this.currentAdmin = currentAdmin;
        this.events = events;
        this.alerts = alerts;
        this.emergency = emergency;
    }

    /** What the product sells for now: the least it can be bought for, and each choice and extra by its name. */
    public Map<String, Long> prices(ShopProduct product) {
        var prices = new LinkedHashMap<String, Long>();
        var sold = options.of(product, false);
        prices.put(LOWEST, product.getPrice() + sold.choices().stream().mapToLong(choice -> choice.price()).min().orElse(0));
        sold.choices().forEach(choice -> prices.put("option " + choice.label(), product.getPrice() + choice.price()));
        sold.extras().forEach(extra -> prices.put("extra " + extra.label(), extra.price()));
        return prices;
    }

    /** The changed prices for the audit log ("price=1000000>900000"), null when none changed; tells a large drop. */
    public String changed(ShopProduct product, Map<String, Long> before) {
        var changes = new ArrayList<String>();
        var drops = new ArrayList<String>();
        var after = prices(product);
        var now = Instant.now();
        highs.values().removeIf(high -> high.at().plus(WITHIN).isBefore(now));
        for (var entry : after.entrySet()) {
            var old = before.get(entry.getKey());
            var price = entry.getValue();
            if (old == null || old.equals(price)) {
                continue;
            }
            changes.add(entry.getKey() + "=" + old + ">" + price);
            var key = product.getId() + ":" + entry.getKey();
            var high = highs.merge(key, new High(old, now), (kept, seen) -> kept.price() >= seen.price() ? kept : seen);
            if (price < old && price * 2 <= high.price()) {
                drops.add((entry.getKey().equals(LOWEST) ? "" : entry.getKey().substring(entry.getKey().indexOf(' ') + 1) + " ")
                        + String.format("%,d원에서 %,d원으로", high.price(), price));
            }
        }
        if (!drops.isEmpty()) {
            events.publishEvent(new Dropped(product.getId(), product.getName(), summary(drops),
                    currentAdmin.require().getUser().getUsername()));
        }
        var detail = String.join(",", changes);
        return detail.isEmpty() ? null : detail.length() > MAX_DETAIL ? detail.substring(0, MAX_DETAIL - 1) + "…" : detail;
    }

    @TransactionalEventListener
    public void onDropped(Dropped dropped) {
        // Every drop is news: each has a key of its own instead of being counted on an open alert.
        var key = dropped.productId() + ":" + Instant.now();
        var title = "쇼핑몰 가격이 크게 내려감 (" + clip(dropped.name()) + ")";
        var message = "관리자 " + dropped.username() + " 계정이 '" + clip(dropped.name()) + "'의 가격을 " + dropped.what()
                + " 내렸습니다. 맞는 가격이 아니면 되돌리고, 그 사이 들어온 주문을 확인하세요. 본인이 한 일이 아니면 '관리자 관리'에서 "
                + "그 관리자의 활성을 끄세요.";
        alerts.raise(KIND, key, title, message);
        emergency.send(SecurityAlert.ID, KIND + ":" + key, title, message);
    }

    private static String summary(List<String> drops) {
        return drops.size() == 1 ? drops.getFirst() : drops.getFirst() + "(그 밖에 " + (drops.size() - 1) + "개도)";
    }

    private static String clip(String name) {
        return name.length() > 50 ? name.substring(0, 49) + "…" : name;
    }
}
