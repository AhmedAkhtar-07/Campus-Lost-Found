package com.lostfound.activity.dto;

import com.lostfound.activity.ActivityKind;

import java.time.Instant;

/**
 * UC-23 ("My Activity") feed entry.
 *
 * <p>{@code reportType} (LOST/FOUND or null) and {@code bidOutcome}
 * (ACTIVE/WON/LOST or null) are optional context the frontend uses to
 * sub-bucket entries within the L&F and Auctions tabs without parsing titles.
 */
public record ActivityItem(
    ActivityKind kind,
    Instant timestamp,
    String title,
    String subtitle,
    String link,
    String reportType,
    String bidOutcome
) {
    public ActivityItem(ActivityKind kind, Instant timestamp, String title, String subtitle, String link) {
        this(kind, timestamp, title, subtitle, link, null, null);
    }
}
