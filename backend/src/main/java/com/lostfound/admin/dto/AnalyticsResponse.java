package com.lostfound.admin.dto;

import java.math.BigDecimal;
import java.util.Map;

public record AnalyticsResponse(
    long totalUsers,
    long activeUsers,
    long blockedUsers,
    long totalReports,
    Map<String, Long> reportsByStatus,
    Map<String, Long> reportsByType,
    Map<String, Long> reportsByCategory,
    /** Most common locations across all reports — top 5, descending count. */
    Map<String, Long> topLocations,
    long totalClaims,
    Map<String, Long> claimsByStatus,
    long totalAuctions,
    Map<String, Long> auctionsByStatus,
    BigDecimal totalPaymentVolumePkr,
    long totalBarters,
    Map<String, Long> bartersByStatus
) {}
