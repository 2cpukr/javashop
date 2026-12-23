package com.javaboard.shop.service;

import com.javaboard.service.member.MemberLookup;
import com.javaboard.service.settings.ServiceTimeZone;
import org.springframework.stereotype.Component;

/** What orders take from javaboard (the member, the service time zone), the shop's log and the order's history. */
@Component
public record OrderSupport(MemberLookup members, ShopAudit audit, ServiceTimeZone timeZone, ShopOrderEvents events) {
}
