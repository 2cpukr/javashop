package com.javaboard.shop.dto;

import java.time.Instant;

/**
 * A line of an order's history: when (and "MM-dd HH:mm" in the service time zone), what happened, and who did it (null in
 * the member's history).
 */
public record OrderEventLine(Instant at, String when, String text, String by) {
}
