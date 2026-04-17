package com.lostfound.activity.dto;

import com.lostfound.activity.ActivityKind;

import java.time.Instant;

public record ActivityItem(
    ActivityKind kind,
    Instant timestamp,
    String title,
    String subtitle,
    String link
) {}
