package com.javaboard.shop.repository;

import com.javaboard.shop.admin.ShopLogKind;
import com.javaboard.shop.domain.ShopAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface ShopAuditLogRepository extends JpaRepository<ShopAuditLog, Long>, JpaSpecificationExecutor<ShopAuditLog> {

    /** One record an account's actions were about, and when the last of them was. */
    interface TargetLastSeen {

        String getTargetId();

        Instant getLastSeen();
    }

    /** What the account's {@code action} since {@code since} was about, each once. */
    @Query("""
            select l.targetId as targetId, max(l.createdAt) as lastSeen from ShopAuditLog l
            where l.userId = :userId and l.action = :action and l.createdAt >= :since group by l.targetId""")
    List<TargetLastSeen> findTargetsLastSeen(Long userId, String action, Instant since);

    long countByActionAndCreatedAtGreaterThanEqual(String action, Instant since);

    @Modifying
    @Query("delete from ShopAuditLog l where l.kind = :kind and l.createdAt < :before")
    int deleteBefore(ShopLogKind kind, Instant before);
}
