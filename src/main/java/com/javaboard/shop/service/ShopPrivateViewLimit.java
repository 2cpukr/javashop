package com.javaboard.shop.service;

import com.javaboard.domain.audit.AuditActionType;
import com.javaboard.domain.security.AdminUser;
import com.javaboard.exception.BusinessException;
import com.javaboard.repository.audit.AdminAuditLogRepository;
import com.javaboard.repository.audit.TargetLastSeen;
import com.javaboard.repository.common.NewTransaction;
import com.javaboard.security.AdminAccounts;
import com.javaboard.security.CurrentAdmin;
import com.javaboard.service.emergency.EmergencyAlerts;
import com.javaboard.service.emergency.SecurityAlert;
import com.javaboard.service.settings.AppliedLimit;
import com.javaboard.service.settings.AppliedLimits;
import com.javaboard.service.settings.DisplayTime;
import com.javaboard.service.system.AdminAlerts;
import com.javaboard.shop.admin.ShopAuditAction;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * How many orders (recipient, phone, address) and how many refund accounts one administrator may open: {@code per-hour}
 * (60) within an hour and {@code per-day} (300) within 24 hours of each, super administrators too. A stolen
 * administrator account could otherwise read every customer's address in minutes. As javaboard's limit on member info,
 * it is counted from the audit log, opening the same one again takes nothing, and the numbers are read from the
 * server's environment only. Going over refuses only the opening and tells the administrators (admin alert, and
 * Telegram for those who receive 보안 경고).
 */
@Component
public class ShopPrivateViewLimit implements AppliedLimits {

    public static final String KIND = "SHOP_PRIVATE_VIEW_LIMIT";
    /** One administrator's going over the same period is alerted at most this often by this server. */
    private static final Duration ALERT_GAP = Duration.ofMinutes(10);

    private record Period(String key, String name, Duration length, int most) {

        String text() {
            return name + " " + String.format("%,d", most) + "건";
        }
    }

    /** The refusal, with what {@link #tell} alerts of once the refused transaction has ended. */
    private static final class Exceeded extends BusinessException {

        private final String key;
        private final String username;
        private final String what;
        private final String limit;

        private Exceeded(AdminUser admin, String what, String key, Period period, String again) {
            super(HttpStatus.TOO_MANY_REQUESTS, what + " 보기는 관리자마다 " + period.text() + "까지 할 수 있습니다. "
                    + again + "부터 다시 볼 수 있습니다.");
            this.key = key;
            this.username = admin.getUser().getUsername();
            this.what = what;
            this.limit = period.text();
        }
    }

    private final AdminAuditLogRepository logs;
    private final CurrentAdmin currentAdmin;
    private final AdminAccounts admins;
    private final NewTransaction transaction;
    private final AdminAlerts alerts;
    private final EmergencyAlerts emergency;
    private final DisplayTime displayTime;
    private final Period hour;
    private final Period day;
    private final Map<String, Instant> told = new ConcurrentHashMap<>();

    public ShopPrivateViewLimit(AdminAuditLogRepository logs, CurrentAdmin currentAdmin, AdminAccounts admins,
                                NewTransaction transaction, AdminAlerts alerts, EmergencyAlerts emergency,
                                DisplayTime displayTime,
                                @Value("${javashop.admin.private-views.per-hour:${JAVASHOP_ADMIN_PRIVATE_VIEWS_PER_HOUR:60}}") int perHour,
                                @Value("${javashop.admin.private-views.per-day:${JAVASHOP_ADMIN_PRIVATE_VIEWS_PER_DAY:300}}") int perDay) {
        if (perHour < 1 || perDay < 1) {
            throw new IllegalStateException("javashop.admin.private-views.per-hour and per-day must be 1 or more");
        }
        this.logs = logs;
        this.currentAdmin = currentAdmin;
        this.admins = admins;
        this.transaction = transaction;
        this.alerts = alerts;
        this.emergency = emergency;
        this.displayTime = displayTime;
        this.hour = new Period("hour", "1시간", Duration.ofHours(1), perHour);
        this.day = new Period("day", "하루", Duration.ofDays(1), perDay);
    }

    /** Opens an order with {@code open}, which writes its {@code SHOP_ORDER_VIEW} audit row. */
    public <T> T order(Long orderId, Supplier<T> open) {
        return within("주문", ShopAuditAction.SHOP_ORDER_VIEW, orderId, open);
    }

    /** Shows a refund account with {@code open}, which writes its {@code SHOP_REFUND_ACCOUNT_VIEW} audit row. */
    public <T> T refundAccount(Long returnId, Supplier<T> open) {
        return within("환불 계좌", ShopAuditAction.SHOP_REFUND_ACCOUNT_VIEW, returnId, open);
    }

    /** The transaction ends before an excess is told, so the alert outlives the refusal. */
    private <T> T within(String what, AuditActionType action, Long id, Supplier<T> open) {
        try {
            return transaction.get(() -> {
                check(what, action, String.valueOf(id));
                return open.get();
            });
        } catch (Exceeded refused) {
            tell(refused);
            throw refused;
        }
    }

    /** Holds the administrator's row until the audit row is written, so requests sent at once are counted one by one. */
    private void check(String what, AuditActionType action, String id) {
        var admin = currentAdmin.require();
        admins.hold(admin);
        var now = Instant.now();
        var seen = logs.findTargetsLastSeen(admin.getUser().getId(), List.of(action.name()), now.minus(day.length()));
        // The day first: when both are used up, its wait is the longer one.
        for (var period : List.of(day, hour)) {
            var since = now.minus(period.length());
            var within = seen.stream().filter(target -> !target.getLastSeen().isBefore(since)).toList();
            if (within.size() < period.most() || within.stream().anyMatch(target -> id.equals(target.getTargetId()))) {
                continue;
            }
            // There is room again when all but most - 1 of them have left the period.
            var frees = within.stream().map(TargetLastSeen::getLastSeen).sorted()
                    .skip(within.size() - period.most()).findFirst().orElse(now).plus(period.length());
            throw new Exceeded(admin, what, action.name() + ":" + period.key() + ":" + admin.getId(), period,
                    displayTime.formatMinutes(frees.plusSeconds(59)));
        }
    }

    private void tell(Exceeded refused) {
        var now = Instant.now();
        var due = new boolean[1];
        told.compute(refused.key, (key, last) -> {
            due[0] = last == null || !last.plus(ALERT_GAP).isAfter(now);
            return due[0] ? now : last;
        });
        if (!due[0]) {
            return;
        }
        var title = "쇼핑몰 " + refused.what + " 보기 한도 넘음 (" + refused.username + ")";
        var message = "관리자 " + refused.username + " 계정이 쇼핑몰 " + refused.what + " 보기 한도(" + refused.limit
                + ")를 넘겨 보기가 막혔습니다. 본인이 한 일이 아니면 계정을 빼앗긴 것일 수 있으니 '관리자 관리'에서 그 관리자의 "
                + "활성을 끄고, 무엇을 봤는지 '관리자 감사 로그'에서 확인하세요.";
        alerts.raise(KIND, refused.key, title, message);
        emergency.send(SecurityAlert.ID, KIND + ":" + refused.key + ":" + now.getEpochSecond(), title, message);
    }

    @Override
    public List<AppliedLimit> appliedLimits() {
        return List.of(AppliedLimit.server(221, "관리자 화면", "쇼핑몰에서 연 주문 수, 환불 계좌 수(따로 셈)", AppliedLimit.PER_ADMIN,
                List.of(hour.text(), day.text()), "주문·계좌 보기만 거절, 시간이 지나면 풀림"));
    }
}
