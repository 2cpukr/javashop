package com.javaboard.shop.service;

import com.javaboard.domain.audit.AuditOrigin;
import com.javaboard.domain.member.User;
import com.javaboard.security.CurrentAdmin;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.shop.admin.ShopActor;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.ShopAuditLog;
import com.javaboard.shop.repository.ShopAuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes the shop's own log ({@code shop_audit_logs}; nothing of the shop goes to javaboard's audit logs) in the
 * caller's transaction, so the log and the change commit or roll back together. Never secrets, setting values or
 * personal data in the detail. Reading it is {@link ShopLogs}.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class ShopAudit {

    private final ShopAuditLogRepository logs;
    private final CurrentAdmin currentAdmin;

    public ShopAudit(ShopAuditLogRepository logs, CurrentAdmin currentAdmin) {
        this.logs = logs;
        this.currentAdmin = currentAdmin;
    }

    public void recordAdminAction(ShopAuditAction action, String targetId) {
        recordAdminAction(action, targetId, null);
    }

    /** What the signed-in administrator did to the record {@code targetId}. */
    public void recordAdminAction(ShopAuditAction action, String targetId, String detail) {
        require(action, ShopActor.ADMIN);
        save(action, currentAdmin.require().getUser(), targetId, detail, AuditRecorder.currentOrigin());
    }

    /** What the server did by itself (a scheduled job). */
    public void recordSystemAction(ShopAuditAction action, String targetId, String detail) {
        require(action, ShopActor.SYSTEM);
        save(action, null, targetId, detail, AuditOrigin.NONE);
    }

    public void recordMemberAction(ShopAuditAction action, User member, Object targetId) {
        recordMemberAction(action, member, targetId, null);
    }

    /** What a member did, about the record {@code targetId}. */
    public void recordMemberAction(ShopAuditAction action, User member, Object targetId, String detail) {
        require(action, ShopActor.MEMBER);
        save(action, member, String.valueOf(targetId), detail, AuditRecorder.currentOrigin());
    }

    private void save(ShopAuditAction action, User user, String targetId, String detail, AuditOrigin origin) {
        logs.save(new ShopAuditLog(action, user, targetId, detail, origin));
    }

    private static void require(ShopAuditAction action, ShopActor actor) {
        if (action.actor() != actor) {
            throw new IllegalArgumentException(action + " is done by " + action.actor() + ", not " + actor);
        }
    }
}
