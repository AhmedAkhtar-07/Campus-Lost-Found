package com.lostfound.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * NFR-11: persistent record of every login attempt.
 *
 * <p>Captures success / failure plus a short reason code so admins (or post-mortem
 * scripts) can reconstruct who tried to log in, when, and why it failed.
 */
@Entity
@Table(name = "login_audit_log", indexes = {
    @Index(name = "ix_loginaudit_email", columnList = "email"),
    @Index(name = "ix_loginaudit_created", columnList = "created_at")
})
public class LoginAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String email;

    @Column(nullable = false)
    private boolean success;

    /** Short machine-readable reason: "ok", "bad_credentials", "lockout_active", "blocked", "google_ok", etc. */
    @Column(length = 60)
    private String reason;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() { createdAt = Instant.now(); }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }
    public Instant getCreatedAt() { return createdAt; }
}
