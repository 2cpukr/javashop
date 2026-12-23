package com.javaboard.shop.service;

import com.javaboard.domain.audit.AuditOrigin;
import com.javaboard.service.emergency.JobFailureAlert;
import com.javaboard.service.emergency.ServerErrorTelegramAlert;
import com.javaboard.service.member.MemberRecords;
import com.javaboard.service.modulelog.ModuleLogRecord;
import com.javaboard.service.modulelog.ModuleLogs;
import com.javaboard.shop.admin.ShopActor;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.controller.admin.ShopAdminEntrance;
import com.javaboard.shop.domain.ShopAuditLog;
import com.javaboard.shop.domain.ShopErrorTrace;
import com.javaboard.shop.repository.ShopAuditLogRepository;
import com.javaboard.shop.repository.ShopErrorTraceRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Takes what javaboard would log about the shop's addresses, its admin door and its jobs into the shop's own log:
 * javaboard's logs keep nothing of the shop. A server error or a failed job is told by Telegram, the same one at most
 * once per {@link #GAP}; a job that went well leaves no row.
 */
@Component
public class ShopModuleLogs implements ModuleLogs {

    static final Duration GAP = Duration.ofMinutes(10);
    private static final List<String> PATHS = List.of("/shop", "/" + ShopAdminEntrance.PATH, "/api/v1/shop", "/api/admin/shop",
            "/shop-images", "/site-ui/shop", "/admin/shop-ui");

    private final ShopAuditLogRepository logs;
    private final ShopErrorTraceRepository traces;
    private final MemberRecords members;
    private final ShopAlerts alerts;
    private final Map<String, Instant> told = new ConcurrentHashMap<>();

    public ShopModuleLogs(ShopAuditLogRepository logs, ShopErrorTraceRepository traces, MemberRecords members,
                          ShopAlerts alerts) {
        this.logs = logs;
        this.traces = traces;
        this.members = members;
        this.alerts = alerts;
    }

    @Override
    public boolean ownsPath(String path) {
        return PATHS.stream().anyMatch(own -> path.equals(own) || path.startsWith(own + "/"));
    }

    @Override
    public String jobPackage() {
        return "com.javaboard.shop";
    }

    @Override
    @Transactional
    public void write(ModuleLogRecord record) {
        switch (record.kind()) {
            case SIGN_IN -> save(record, record.failed() ? ShopAuditAction.SHOP_SIGN_IN_FAILED : ShopAuditAction.SHOP_SIGN_IN,
                    record.detail());
            case REFUSED -> save(record, ShopAuditAction.SHOP_REFUSED, record.detail());
            case RATE_LIMIT -> save(record, ShopAuditAction.SHOP_RATE_LIMIT, record.detail());
            case NOT_FOUND -> save(record, ShopAuditAction.SHOP_NOT_FOUND, record.count() + "번, 마지막 주소 " + record.path());
            case SLOW_QUERY -> save(record, ShopAuditAction.SHOP_SLOW_QUERY, record.path() + "\n" + record.detail());
            case SERVER_ERROR -> {
                var where = record.status() + " " + record.method() + " " + record.path();
                var row = save(record, ShopAuditAction.SHOP_SERVER_ERROR, where + "\n" + record.what());
                traces.save(new ShopErrorTrace(row, record.detail()));
                // Never the error's message: it may hold personal data.
                tell(ServerErrorTelegramAlert.ID, "쇼핑몰 서버 오류: " + record.what().substring(record.what().lastIndexOf('.') + 1),
                        where + "\n쇼핑몰 관리의 '쇼핑몰 로그'에서 자세히 확인하세요.");
            }
            case JOB -> {
                if (record.failed()) {
                    save(record, ShopAuditAction.SHOP_JOB_FAILED, record.what() + "\n" + record.detail());
                    tell(JobFailureAlert.ID, "쇼핑몰 예약 작업 실패: " + record.what(), "쇼핑몰 관리의 '쇼핑몰 로그'에서 확인하세요.");
                }
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public long signInFailuresSince(Instant since) {
        return logs.countByActionAndCreatedAtGreaterThanEqual(ShopAuditAction.SHOP_SIGN_IN_FAILED.name(), since);
    }

    private ShopAuditLog save(ModuleLogRecord record, ShopAuditAction action, String detail) {
        var actor = action.actor() == ShopActor.VISITOR && record.userId() != null ? ShopActor.MEMBER : action.actor();
        var username = record.userId() == null ? null : members.usernames(List.of(record.userId())).get(record.userId());
        return logs.save(new ShopAuditLog(action, actor, record.userId(), username, null, detail,
                new AuditOrigin(record.ipAddress(), record.userAgent())));
    }

    private void tell(String receives, String title, String message) {
        var now = Instant.now();
        told.values().removeIf(last -> last.plus(GAP).isBefore(now));
        if (told.putIfAbsent(title, now) == null) {
            alerts.tell(receives, title, message);
        }
    }
}
