package com.javaboard.shop.service;

import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.service.member.MemberLookup;
import com.javaboard.service.settings.ServiceTimeZone;
import org.springframework.stereotype.Component;

/** What orders take from javaboard (the member, the audit log, the service time zone) and the order's history. */
@Component
public record OrderSupport(MemberLookup members, AuditRecorder audit, ServiceTimeZone timeZone, ShopOrderEvents events) {
}
