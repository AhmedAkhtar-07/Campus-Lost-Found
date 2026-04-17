package com.lostfound.claim;

import com.lostfound.auth.User;
import com.lostfound.lostfound.LostFoundReport;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
    name = "claim_requests",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_claim_per_claimant_report",
        columnNames = {"claimant_id", "found_report_id"}
    )
)
public class ClaimRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "found_report_id", nullable = false)
    private LostFoundReport foundReport;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claimant_id", nullable = false)
    private User claimant;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ClaimStatus status = ClaimStatus.PENDING;

    /** Parallel to the FOUND report's verificationQuestions list. */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "claim_answers", joinColumns = @JoinColumn(name = "claim_id"))
    @OrderColumn(name = "ord")
    @Column(name = "answer", length = 1000, nullable = false)
    private List<String> answers = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "rejection_reason", length = 30)
    private RejectReason rejectionReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "responded_at")
    private Instant respondedAt;

    @PrePersist
    void onCreate() { createdAt = Instant.now(); }

    public Long getId() { return id; }

    public LostFoundReport getFoundReport() { return foundReport; }
    public void setFoundReport(LostFoundReport foundReport) { this.foundReport = foundReport; }

    public User getClaimant() { return claimant; }
    public void setClaimant(User claimant) { this.claimant = claimant; }

    public ClaimStatus getStatus() { return status; }
    public void setStatus(ClaimStatus status) { this.status = status; }

    public List<String> getAnswers() { return answers; }
    public void setAnswers(List<String> answers) {
        this.answers = answers == null ? new ArrayList<>() : answers;
    }

    public RejectReason getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(RejectReason rejectionReason) { this.rejectionReason = rejectionReason; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getRespondedAt() { return respondedAt; }
    public void setRespondedAt(Instant respondedAt) { this.respondedAt = respondedAt; }
}
