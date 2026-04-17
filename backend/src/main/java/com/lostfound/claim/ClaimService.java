package com.lostfound.claim;

import com.lostfound.auth.User;
import com.lostfound.claim.dto.ClaimDetailResponse;
import com.lostfound.claim.dto.ClaimSummary;
import com.lostfound.common.ApiException;
import com.lostfound.lostfound.LostFoundReport;
import com.lostfound.lostfound.LostFoundReportRepository;
import com.lostfound.lostfound.ReportStatus;
import com.lostfound.lostfound.ReportType;
import com.lostfound.notification.NotificationService;
import com.lostfound.notification.NotificationType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class ClaimService {

    private final ClaimRequestRepository claimRepository;
    private final LostFoundReportRepository reportRepository;
    private final NotificationService notifications;

    public ClaimService(
        ClaimRequestRepository claimRepository,
        LostFoundReportRepository reportRepository,
        NotificationService notifications
    ) {
        this.claimRepository = claimRepository;
        this.reportRepository = reportRepository;
        this.notifications = notifications;
    }

    /** UC-05: claimant submits a claim with verification answers. */
    @Transactional
    public ClaimDetailResponse submit(Long reportId, List<String> answers, User claimant) {
        LostFoundReport report = reportRepository.findById(reportId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Report not found."));

        if (report.getType() != ReportType.FOUND) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only FOUND reports can be claimed.");
        }
        if (report.getStatus() != ReportStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Item is not available to claim (status: " + report.getStatus() + ").");
        }
        if (report.getOwner().getId().equals(claimant.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot claim an item you reported as found.");
        }

        // No duplicate PENDING / ACCEPTED claim by same claimant on same report
        if (claimRepository.existsByFoundReport_IdAndClaimant_IdAndStatusIn(
                reportId, claimant.getId(), List.of(ClaimStatus.PENDING, ClaimStatus.ACCEPTED))) {
            throw new ApiException(HttpStatus.CONFLICT, "You already have an open claim on this item.");
        }

        // Answer count must equal question count (and none blank, validated by DTO)
        int needed = report.getVerificationQuestions().size();
        List<String> trimmed = answers.stream().map(String::trim).toList();
        if (trimmed.size() != needed || trimmed.stream().anyMatch(String::isBlank)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "Please answer all " + needed + " verification questions.");
        }

        ClaimRequest c = new ClaimRequest();
        c.setFoundReport(report);
        c.setClaimant(claimant);
        c.setAnswers(trimmed);
        c.setStatus(ClaimStatus.PENDING);
        ClaimRequest saved = claimRepository.save(c);

        // Notify the finder
        notifications.notify(
            report.getOwner(),
            NotificationType.CLAIM_SUBMITTED,
            "New claim on \"" + report.getTitle() + "\"",
            claimant.getName() + " submitted verification answers. Review and accept or reject.",
            "/reports/" + report.getId()
        );

        return ClaimDetailResponse.from(saved, false, true);
    }

    @Transactional(readOnly = true)
    public List<ClaimSummary> incoming(User finder) {
        return claimRepository.findByFoundReport_Owner_IdOrderByCreatedAtDesc(finder.getId())
            .stream().map(ClaimSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ClaimSummary> outgoing(User claimant) {
        return claimRepository.findByClaimant_IdOrderByCreatedAtDesc(claimant.getId())
            .stream().map(ClaimSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public ClaimDetailResponse get(Long id, User viewer) {
        ClaimRequest c = claimRepository.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Claim not found."));
        boolean isFinder = c.getFoundReport().getOwner().getId().equals(viewer.getId());
        boolean isClaimant = c.getClaimant().getId().equals(viewer.getId());
        if (!isFinder && !isClaimant) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You don't have access to this claim.");
        }
        return ClaimDetailResponse.from(c, isFinder, isClaimant);
    }

    /** UC-06 typical: finder accepts. Other PENDING claims for same report auto-rejected. */
    @Transactional
    public ClaimDetailResponse accept(Long claimId, User finder) {
        ClaimRequest c = mustBeFinder(claimId, finder);
        if (c.getStatus() != ClaimStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Claim is already " + c.getStatus().name().toLowerCase() + ".");
        }

        // Auto-reject all OTHER pending claims on the same report
        LostFoundReport report = c.getFoundReport();
        Long reportId = report.getId();
        List<ClaimRequest> others = claimRepository.findByFoundReport_IdAndStatus(reportId, ClaimStatus.PENDING);
        Instant now = Instant.now();
        for (ClaimRequest other : others) {
            if (!other.getId().equals(c.getId())) {
                other.setStatus(ClaimStatus.REJECTED);
                other.setRejectionReason(RejectReason.NOT_THE_OWNER);
                other.setRespondedAt(now);
                notifications.notify(
                    other.getClaimant(),
                    NotificationType.CLAIM_AUTO_REJECTED,
                    "Claim closed: \"" + report.getTitle() + "\"",
                    "Another claim was accepted on this item before yours could be reviewed.",
                    "/me/claims"
                );
            }
        }

        c.setStatus(ClaimStatus.ACCEPTED);
        c.setRespondedAt(now);

        // FOUND report transitions ACTIVE → CLAIMED
        report.setStatus(ReportStatus.CLAIMED);

        // Notify claimant
        notifications.notify(
            c.getClaimant(),
            NotificationType.CLAIM_ACCEPTED,
            "Your claim on \"" + report.getTitle() + "\" was accepted",
            "Contact details have been shared. Use them to arrange the handover.",
            "/claims/" + c.getId()
        );

        return ClaimDetailResponse.from(c, true, false);
    }

    /** UC-06 alternate: finder rejects with a hard-coded reason. */
    @Transactional
    public ClaimDetailResponse reject(Long claimId, RejectReason reason, User finder) {
        ClaimRequest c = mustBeFinder(claimId, finder);
        if (c.getStatus() != ClaimStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Claim is already " + c.getStatus().name().toLowerCase() + ".");
        }
        c.setStatus(ClaimStatus.REJECTED);
        c.setRejectionReason(reason);
        c.setRespondedAt(Instant.now());

        notifications.notify(
            c.getClaimant(),
            NotificationType.CLAIM_REJECTED,
            "Your claim on \"" + c.getFoundReport().getTitle() + "\" was rejected",
            "Reason: " + reason.name().replace('_', ' ').toLowerCase() + ".",
            "/claims/" + c.getId()
        );

        return ClaimDetailResponse.from(c, true, false);
    }

    /** Returns just the verification questions (for rendering the claim form). */
    @Transactional(readOnly = true)
    public List<String> questionsFor(Long reportId, User viewer) {
        LostFoundReport report = reportRepository.findById(reportId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Report not found."));
        if (report.getType() != ReportType.FOUND) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only FOUND reports have verification questions.");
        }
        if (report.getStatus() != ReportStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "Item is not available to claim.");
        }
        if (report.getOwner().getId().equals(viewer.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot claim your own found item.");
        }
        return List.copyOf(report.getVerificationQuestions());
    }

    private ClaimRequest mustBeFinder(Long claimId, User finder) {
        ClaimRequest c = claimRepository.findById(claimId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Claim not found."));
        if (!c.getFoundReport().getOwner().getId().equals(finder.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the finder can respond to this claim.");
        }
        return c;
    }
}
