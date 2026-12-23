package com.javaboard.shop.service;

import com.javaboard.dto.common.PageNavigation;
import com.javaboard.domain.security.AdminRole;
import com.javaboard.exception.BusinessException;
import com.javaboard.security.CurrentAdmin;
import com.javaboard.service.member.MemberMask;
import com.javaboard.service.settings.AdminListSettings;
import com.javaboard.service.settings.DisplayTime;
import com.javaboard.service.settings.ServiceTimeZone;
import com.javaboard.shop.admin.ShopActor;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.ShopAuditLog;
import com.javaboard.shop.domain.ShopErrorTrace;
import com.javaboard.shop.dto.ShopLogFilter;
import com.javaboard.shop.dto.ShopLogView;
import com.javaboard.shop.repository.ShopAuditLogRepository;
import com.javaboard.shop.repository.ShopErrorTraceRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;

/** Reads the shop's own log for its admin screen, newest first. Writing is {@link ShopAudit}.
 * The log is the super administrators'; the shop's administrators are handed the part about running the shop: without the
 * system's records ({@link ShopAuditAction#system()}), and members' and visitors' username and IP address stay masked. */
@Service
@Transactional(readOnly = true)
public class ShopLogs {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final ShopAuditLogRepository logs;
    private final ShopErrorTraceRepository traces;
    private final ShopAudit audit;
    private final CurrentAdmin currentAdmin;
    private final AdminListSettings listSettings;
    private final ServiceTimeZone timeZone;
    private final DisplayTime displayTime;

    public ShopLogs(ShopAuditLogRepository logs, ShopErrorTraceRepository traces, ShopAudit audit,
                    CurrentAdmin currentAdmin, AdminListSettings listSettings, ServiceTimeZone timeZone, DisplayTime displayTime) {
        this.logs = logs;
        this.traces = traces;
        this.audit = audit;
        this.currentAdmin = currentAdmin;
        this.listSettings = listSettings;
        this.timeZone = timeZone;
        this.displayTime = displayTime;
    }

    /** Signed in as a super administrator. */
    public boolean seesEverything() {
        return currentAdmin.require().getAdminRole() == AdminRole.SUPER_ADMIN;
    }

    /** One page (1-based). */
    public Page<ShopLogView> page(ShopLogFilter filter, int page) {
        var everything = seesEverything();
        return logs.findAll(matching(filter, everything), PageRequest.of(PageNavigation.index(page), listSettings.pageSize(), NEWEST_FIRST))
                .map(log -> view(log, everything));
    }

    /** The username and IP address of a member's or visitor's row; for a super administrator, and every look is a row of
     * its own. */
    @Transactional
    public ShopLogView.Member member(Long id) {
        currentAdmin.requireSuperAdmin();
        var log = logs.findById(id).filter(row -> row.getActor().masked())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "기록을 찾을 수 없습니다."));
        audit.recordAdminAction(ShopAuditAction.SHOP_LOG_VIEW, String.valueOf(id));
        return new ShopLogView.Member(log.getUsername(), log.getIpAddress());
    }

    /** The stack trace of a server error, for a super administrator. */
    public String trace(Long id) {
        currentAdmin.requireSuperAdmin();
        return traces.findById(id).map(ShopErrorTrace::getTrace)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "기록을 찾을 수 없습니다."));
    }

    private Specification<ShopAuditLog> matching(ShopLogFilter filter, boolean everything) {
        var zone = timeZone.zone();
        return (root, query, cb) -> {
            var conditions = new ArrayList<Predicate>();
            if (!everything) {
                conditions.add(root.get("action").in(Arrays.stream(ShopAuditAction.values())
                        .filter(action -> !action.system()).map(Enum::name).toList()));
            }
            if (filter.kind() != null) {
                conditions.add(cb.equal(root.get("kind"), filter.kind()));
            }
            if (filter.action() != null) {
                conditions.add(cb.equal(root.get("action"), filter.action().name()));
            }
            if (filter.from() != null) {
                conditions.add(cb.greaterThanOrEqualTo(root.get("createdAt"), filter.from().atStartOfDay(zone).toInstant()));
            }
            if (filter.to() != null) {
                conditions.add(cb.lessThan(root.get("createdAt"), filter.to().plusDays(1).atStartOfDay(zone).toInstant()));
            }
            if (!filter.query().isEmpty()) {
                var who = cb.or(cb.equal(root.get("username"), filter.query()), cb.equal(root.get("ipAddress"), filter.query()));
                // A search must not tell what is masked in a member's row either.
                conditions.add(cb.or(cb.equal(root.get("targetId"), filter.query()),
                        everything ? who : cb.and(cb.equal(root.get("actor"), ShopActor.ADMIN), who)));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }

    private ShopLogView view(ShopAuditLog log, boolean everything) {
        var action = ShopAuditAction.find(log.getAction());
        var masked = log.getActor().masked();
        var target = action.map(ShopAuditAction::target).orElse("");
        return new ShopLogView(log.getId(), displayTime.format(log.getCreatedAt()), log.getKind().label(), log.getActor().label(),
                masked ? MemberMask.username(log.getUsername()) : log.getUsername(),
                action.map(ShopAuditAction::label).orElse(log.getAction()),
                log.getTargetId() == null ? target
                        : log.getTargetId().chars().allMatch(Character::isDigit) ? target + " #" + log.getTargetId() : target,
                detail(log), masked ? MemberMask.ip(log.getIpAddress()) : log.getIpAddress(), log.getUserAgent(),
                everything && masked && (log.getUsername() != null || log.getIpAddress() != null),
                action.orElse(null) == ShopAuditAction.SHOP_SERVER_ERROR,
                action.orElse(null) == ShopAuditAction.SHOP_ALERT);
    }

    /** A record that is not a number (a setting's name) is part of the detail; an alert says it in words already. */
    private static String detail(ShopAuditLog log) {
        var named = log.getTargetId() != null && !log.getTargetId().chars().allMatch(Character::isDigit)
                && !log.getAction().equals(ShopAuditAction.SHOP_ALERT.name());
        if (!named) {
            return log.getDetail();
        }
        return log.getDetail() == null ? log.getTargetId() : log.getTargetId() + ", " + log.getDetail();
    }
}
