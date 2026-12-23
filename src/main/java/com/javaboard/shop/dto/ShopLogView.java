package com.javaboard.shop.dto;

/**
 * A row of the shop's log as listed; a member's or visitor's username and IP address are masked ({@code masked}) until an
 * administrator asks for them; {@code trace}: a stack trace can be read.
 */
public record ShopLogView(Long id, String at, String kind, String actor, String username, String action, String target,
                          String detail, String ip, String userAgent, boolean masked, boolean trace,
                          boolean alert) {

    /** Who a member's row was. */
    public record Member(String username, String ip) {
    }
}
