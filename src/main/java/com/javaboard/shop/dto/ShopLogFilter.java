package com.javaboard.shop.dto;

import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.admin.ShopLogKind;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDate;
import java.util.Optional;

/**
 * What the shop's log screen is narrowed to: a kind, an action, days in the service time zone (both included) and a
 * whole username, IP address or record number ({@code q}; no parts of one, as members' are masked on the list).
 */
public record ShopLogFilter(ShopLogKind kind, ShopAuditAction action, LocalDate from, LocalDate to, String query) {

    public static final int MAX_QUERY = 100;

    public ShopLogFilter {
        query = query == null ? "" : query.strip();
        if (query.length() > MAX_QUERY) {
            query = query.substring(0, MAX_QUERY);
        }
        if (from != null && to != null && from.isAfter(to)) {
            var swap = from;
            from = to;
            to = swap;
        }
    }

    public static ShopLogFilter of(String kind, String action, LocalDate from, LocalDate to, String query) {
        return new ShopLogFilter(ShopLogKind.find(kind).orElse(null), ShopAuditAction.find(action).orElse(null), from, to, query);
    }

    /** Nothing narrows it but its kind. */
    public boolean isEmpty() {
        return action == null && from == null && to == null && query.isEmpty();
    }

    /** The screen's address keeping this filter, for the page links. */
    public String link(String path) {
        return UriComponentsBuilder.fromPath(path)
                .queryParamIfPresent("kind", Optional.ofNullable(kind).map(ShopLogKind::key))
                .queryParamIfPresent("action", Optional.ofNullable(action).map(Enum::name))
                .queryParamIfPresent("from", Optional.ofNullable(from))
                .queryParamIfPresent("to", Optional.ofNullable(to))
                .queryParamIfPresent("q", query.isEmpty() ? Optional.empty() : Optional.of(query))
                .encode().build().toUriString();
    }
}
