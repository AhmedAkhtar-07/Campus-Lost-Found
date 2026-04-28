package com.lostfound.lostfound.dto;

import com.lostfound.lostfound.ContactPreference;
import com.lostfound.lostfound.ItemCategory;
import com.lostfound.lostfound.LostFoundReport;
import com.lostfound.lostfound.ReportStatus;
import com.lostfound.lostfound.ReportType;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

public record ReportResponse(
    Long id,
    ReportType type,
    String title,
    ItemCategory category,
    String description,
    String location,
    LocalDateTime itemDate,
    ContactPreference contactPreference,
    ReportStatus status,
    String ownerName,
    Long ownerId,
    List<String> photoUrls,
    Instant createdAt,
    Instant updatedAt
) {
    public static ReportResponse from(LostFoundReport r) {
        List<String> urls = r.getPhotos().stream()
            .map(fn -> "/api/uploads/reports/" + r.getId() + "/" + fn)
            .toList();
        return new ReportResponse(
            r.getId(),
            r.getType(),
            r.getTitle(),
            r.getCategory(),
            r.getDescription(),
            r.getLocation(),
            r.getItemDate(),
            r.getContactPreference(),
            r.getStatus(),
            r.getOwner().getName(),
            r.getOwner().getId(),
            urls,
            r.getCreatedAt(),
            r.getUpdatedAt()
        );
    }
}
