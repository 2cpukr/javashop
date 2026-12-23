package com.javaboard.shop.dto;

/** A product's shown reviews: how many and their average stars (0 without any). */
public record ReviewSummary(long count, double average) {

    public static final ReviewSummary NONE = new ReviewSummary(0, 0);

    /** The average with one decimal ("4.5"). */
    public String averageText() {
        return String.format(java.util.Locale.ROOT, "%.1f", average);
    }

    /** The average as five stars, rounded to a whole star. */
    public String stars() {
        return stars((int) Math.round(average));
    }

    static String stars(int filled) {
        var on = Math.clamp(filled, 0, 5);
        return "★".repeat(on) + "☆".repeat(5 - on);
    }
}
