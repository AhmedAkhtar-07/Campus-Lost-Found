package com.lostfound.admin.dto;

import com.lostfound.admin.ModerationActionKind;
import com.lostfound.admin.ModerationLog;

import java.time.Instant;

/** UC-19/20 audit-log row, surfaced on the admin /admin/audit page. */
public record ModerationLogEntry(
    Long id,
    ModerationActionKind kind,
    Long targetId,
    String targetLabel,
    Long adminId,
    String adminName,
    String reason,
    Instant createdAt
) {
    public static ModerationLogEntry from(ModerationLog l) {
        return new ModerationLogEntry(
            l.getId(), l.getKind(), l.getTargetId(), l.getTargetLabel(),
            l.getAdminId(), l.getAdminName(), l.getReason(), l.getCreatedAt()
        );
    }
}
