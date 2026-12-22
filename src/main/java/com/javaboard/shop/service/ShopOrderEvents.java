package com.javaboard.shop.service;

import com.javaboard.security.CurrentAdmin;
import com.javaboard.service.member.MemberRecords;
import com.javaboard.service.settings.ServiceTimeZone;
import com.javaboard.shop.domain.OrderEventKind;
import com.javaboard.shop.domain.ShopOrderEvent;
import com.javaboard.shop.domain.ShopOrderEvent.Actor;
import com.javaboard.shop.dto.OrderEventLine;
import com.javaboard.shop.repository.ShopOrderEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

/**
 * An order's history (상태 기록): each change is written in the same transaction as the change, with who made it. The
 * administrators read it with the administrator's id; the member reads it without names.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class ShopOrderEvents {

    private final ShopOrderEventRepository events;
    private final CurrentAdmin currentAdmin;
    private final MemberRecords members;
    private final ServiceTimeZone timeZone;

    public ShopOrderEvents(ShopOrderEventRepository events, CurrentAdmin currentAdmin, MemberRecords members,
                           ServiceTimeZone timeZone) {
        this.events = events;
        this.currentAdmin = currentAdmin;
        this.members = members;
        this.timeZone = timeZone;
    }

    private String when(Instant at) {
        return WHEN.format(at.atZone(timeZone.zone()));
    }

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    public void byMember(Long orderId, OrderEventKind kind, String detail) {
        events.save(new ShopOrderEvent(orderId, kind, detail, Actor.MEMBER, null));
    }

    public void byAdmin(Long orderId, OrderEventKind kind, String detail) {
        events.save(new ShopOrderEvent(orderId, kind, detail, Actor.ADMIN, currentAdmin.require().getUser().getId()));
    }

    public void bySystem(Long orderId, OrderEventKind kind, String detail) {
        events.save(new ShopOrderEvent(orderId, kind, detail, Actor.SYSTEM, null));
    }

    /** The history as the administrators read it: when, what, and who (an administrator's id, 회원 or 저절로). */
    @Transactional(readOnly = true)
    public List<OrderEventLine> forAdmin(Long orderId) {
        var rows = events.findByOrderIdOrderById(orderId);
        var names = members.usernames(rows.stream().map(ShopOrderEvent::getActorId).filter(Objects::nonNull).toList());
        return rows.stream().map(row -> new OrderEventLine(row.getCreatedAt(), when(row.getCreatedAt()), row.getKind().adminText(row.getDetail()),
                switch (row.getActorType()) {
                    case MEMBER -> "회원";
                    case SYSTEM -> "저절로";
                    case ADMIN -> row.getActorId() == null ? "관리자" : names.getOrDefault(row.getActorId(), "관리자");
                })).toList();
    }

    /** The history as the member reads it (no administrators' names). */
    @Transactional(readOnly = true)
    public List<OrderEventLine> forMember(Long orderId) {
        return events.findByOrderIdOrderById(orderId).stream()
                .map(row -> new OrderEventLine(row.getCreatedAt(), when(row.getCreatedAt()), row.getKind().memberText(row.getDetail()), null))
                .toList();
    }
}
