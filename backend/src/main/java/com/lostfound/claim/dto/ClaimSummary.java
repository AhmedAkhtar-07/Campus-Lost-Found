package com.lostfound.claim.dto;

import com.lostfound.claim.ClaimRequest;
import com.lostfound.claim.ClaimStatus;
import com.lostfound.claim.RejectReason;
import com.lostfound.lostfound.ReportStatus;

import java.time.Instant;

public record ClaimSummary(
    Long id,
    ClaimStatus status,
    Long reportId,
    String reportTitle,
    ReportStatus reportStatus,
    String reportThumbnailUrl,
    Long claimantId,
    String claimantName,
    String finderName,
    RejectReason rejectionReason,
    Instant createdAt,
    Instant respondedAt
) {
    public static ClaimSummary from(ClaimRequest c) {
        var report = c.getFoundReport();
        String thumb = report.getPhotos().isEmpty() ? null
            : "/api/uploads/reports/" + report.getId() + "/" + report.getPhotos().get(0);
        return new ClaimSummary(
            c.getId(),
            c.getStatus(),
            report.getId(),
            report.getTitle(),
            report.getStatus(),
            thumb,
            c.getClaimant().getId(),
            c.getClaimant().getName(),
            report.getOwner().getName(),
            c.getRejectionReason(),
            c.getCreatedAt(),
            c.getRespondedAt()
        );
    }
}
