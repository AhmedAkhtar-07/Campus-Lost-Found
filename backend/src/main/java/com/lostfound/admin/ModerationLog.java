package com.lostfound.admin;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * UC-19 step 10 / UC-20 step 10: persistent record of every moderation action so we
 * can prove who did what, when, and why. Also powers the "block info: who blocked,
 * when, reason" panel from UC-20 alt 6.
 */
@Entity
@Table(name = "moderation_log", indexes = {
    @Index(name = "ix_modlog_target", columnList = "kind,target_id"),
    @Index(name = "ix_modlog_admin", columnList = "admin_id"),
    @Index(name = "ix_modlog_created", columnList = "created_at")
})
public class ModerationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ModerationActionKind kind;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    /** Human-readable label (e.g. "Report 'Black Backpack'") for audit display. */
    @Column(name = "target_label", length = 255)
    private String targetLabel;

    @Column(name = "admin_id", nullable = false)
    private Long adminId;

    @Column(name = "admin_name", length = 120)
    private String adminName;

    @Column(length = 1000)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() { createdAt = Instant.now(); }

    public Long getId() { return id; }

    public ModerationActionKind getKind() { return kind; }
    public void setKind(ModerationActionKind kind) { this.kind = kind; }

    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }

    public String getTargetLabel() { return targetLabel; }
    public void setTargetLabel(String targetLabel) { this.targetLabel = targetLabel; }

    public Long getAdminId() { return adminId; }
    public void setAdminId(Long adminId) { this.adminId = adminId; }

    public String getAdminName() { return adminName; }
    public void setAdminName(String adminName) { this.adminName = adminName; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public Instant getCreatedAt() { return createdAt; }
}
