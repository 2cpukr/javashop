package com.javaboard.shop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** The stack trace of a server error in the shop's log, apart from it so that the list does not read it; goes with it. */
@Entity
@Table(name = "shop_error_traces")
public class ShopErrorTrace {

    @Id
    @Column(name = "log_id")
    private Long logId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "log_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ShopAuditLog log;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String trace;

    protected ShopErrorTrace() {
    }

    public ShopErrorTrace(ShopAuditLog log, String trace) {
        this.log = log;
        this.trace = trace;
    }

    public String getTrace() { return trace; }
}
