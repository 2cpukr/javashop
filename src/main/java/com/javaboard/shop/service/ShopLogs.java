package com.javaboard.shop.service;

import com.javaboard.dto.common.PageNavigation;
import com.javaboard.exception.BusinessException;
import com.javaboard.service.member.MemberMask;
import com.javaboard.service.settings.AdminListSettings;
import com.javaboard.service.settings.DisplayTime;
import com.javaboard.service.settings.ServiceTimeZone;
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

/** Reads the shop's own log for its admin screen, newest first. Writing is {@link ShopAudit}. */
@Service
@Transactional(readOnly = true)
public class ShopLogs {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final ShopAuditLogRepository logs;
    private final ShopErrorTraceRepository traces;
    private final ShopAudit audit;
    private final AdminListSettings listSettings;
    private final ServiceTimeZone timeZone;
    private final DisplayTime displayTime;

    public ShopLogs(ShopAuditLogRepository logs, ShopErrorTraceRepository traces, ShopAudit audit, AdminListSettings listSettings,
                    ServiceTimeZone timeZone, DisplayTime displayTime) {
        this.logs = logs;
        this.traces = traces;
        this.audit = audit;
        this.listSettings = listSettings;
        this.timeZone = timeZone;
        this.displayTime = displayTime;
    }

    /** One page (1-based). */
    public Page<ShopLogView> page(ShopLogFilter filter, int page) {
        return logs.findAll(matching(filter), PageRequest.of(PageNavigation.index(page), listSettings.pageSize(), NEWEST_FIRST))
                .map(this::view);
    }

    /** The username and IP address of a member's or visitor's row; every look is a row of its own. */
    @Transactional
    public ShopLogView.Member member(Long id) {
        var log = logs.findById(id).filter(row -> row.getActor().masked())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "기록을 찾을 수 없습니다."));
        audit.recordAdminAction(ShopAuditAction.SHOP_LOG_VIEW, String.valueOf(id));
        return new ShopLogView.Member(log.getUsername(), log.getIpAddress());
    }

    /** The stack trace of a server error. */
    public String trace(Long id) {
        return traces.findById(id).map(ShopErrorTrace::getTrace)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "기록을 찾을 수 없습니다."));
    }

    private Specification<ShopAuditLog> matching(ShopLogFilter filter) {
        var zone = timeZone.zone();
        return (root, query, cb) -> {
            var conditions = new ArrayList<Predicate>();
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
                conditions.add(cb.or(cb.equal(root.get("username"), filter.query()),
                        cb.equal(root.get("ipAddress"), filter.query()), cb.equal(root.get("targetId"), filter.query())));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }

    private ShopLogView view(ShopAuditLog log) {
        var action = ShopAuditAction.find(log.getAction());
        var masked = log.getActor().masked();
        var target = action.map(ShopAuditAction::target).orElse("");
        return new ShopLogView(log.getId(), displayTime.format(log.getCreatedAt()), log.getKind().label(), log.getActor().label(),
                masked ? MemberMask.username(log.getUsername()) : log.getUsername(),
                action.map(ShopAuditAction::label).orElse(log.getAction()),
                log.getTargetId() == null ? target
                        : log.getTargetId().chars().allMatch(Character::isDigit) ? target + " #" + log.getTargetId() : target,
                detail(log), masked ? MemberMask.ip(log.getIpAddress()) : log.getIpAddress(), log.getUserAgent(),
                masked && (log.getUsername() != null || log.getIpAddress() != null), action.orElse(null) == ShopAuditAction.SHOP_SERVER_ERROR,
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
