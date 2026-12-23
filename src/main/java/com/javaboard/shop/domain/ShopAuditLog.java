package com.javaboard.shop.domain;

import com.javaboard.domain.audit.AuditOrigin;
import com.javaboard.domain.member.User;
import com.javaboard.shop.admin.ShopActor;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.admin.ShopLogKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * A row of the shop's own log: who (null for what the server did by itself), what, on which record and from where.
 * The username is kept as it was; once the member is purged it is their alias ({@code ShopMemberDataCleaner}).
 */
@Entity
@Table(name = "shop_audit_logs")
public class ShopAuditLog {

    private static final int MAX_DETAIL = 1000;
    private static final int MAX_USER_AGENT = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ShopLogKind kind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ShopActor actor;

    @Column(name = "user_id")
    private Long userId;

    @Column(length = 100)
    private String username;

    @Column(nullable = false, length = 60)
    private String action;

    @Column(name = "target_id", length = 100)
    private String targetId;

    @Column(length = MAX_DETAIL)
    private String detail;

    @Column(name = "ip_address", length = 100)
    private String ipAddress;

    @Column(name = "user_agent", length = MAX_USER_AGENT)
    private String userAgent;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ShopAuditLog() {
    }

    public ShopAuditLog(ShopAuditAction action, User user, String targetId, String detail, AuditOrigin origin) {
        this(action, action.actor(), user == null ? null : user.getId(), user == null ? null : user.getUsername(), targetId,
                detail, origin);
    }

    /** With who it was when the action does not say ({@code ShopModuleLogs}). */
    public ShopAuditLog(ShopAuditAction action, ShopActor actor, Long userId, String username, String targetId,
                        String detail, AuditOrigin origin) {
        this.kind = action.kind();
        this.actor = actor;
        this.action = action.name();
        this.userId = userId;
        this.username = username;
        this.targetId = targetId;
        this.detail = clip(detail, MAX_DETAIL);
        this.ipAddress = origin.ipAddress();
        this.userAgent = clip(origin.userAgent(), MAX_USER_AGENT);
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    private static String clip(String text, int most) {
        return text == null || text.length() <= most ? text : text.substring(0, most);
    }

    public Long getId() { return id; }
    public ShopLogKind getKind() { return kind; }
    public ShopActor getActor() { return actor; }
    public Long getUserId() { return userId; }
    public String getUsername() { return username; }
    public String getAction() { return action; }
    public String getTargetId() { return targetId; }
    public String getDetail() { return detail; }
    public String getIpAddress() { return ipAddress; }
    public String getUserAgent() { return userAgent; }
    public Instant getCreatedAt() { return createdAt; }
}
