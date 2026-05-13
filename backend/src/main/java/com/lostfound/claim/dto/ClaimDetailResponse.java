package com.lostfound.claim.dto;

import com.lostfound.claim.ClaimRequest;
import com.lostfound.claim.ClaimStatus;
import com.lostfound.claim.RejectReason;
import com.lostfound.lostfound.ContactPreference;
import com.lostfound.lostfound.ReportStatus;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public record ClaimDetailResponse(
    Long id,
    ClaimStatus status,
    Instant createdAt,
    Instant respondedAt,
    boolean isFinder,
    boolean isClaimant,
    ReportSnapshot report,
    Party claimant,
    Party finder,
    List<QuestionAnswer> qa,
    RejectReason rejectionReason,
    /** Populated only when status == ACCEPTED. */
    ContactExchange contacts,
    /** Two-sided handover state — set only when claim is ACCEPTED. */
    Boolean finderConfirmed,
    Boolean claimantConfirmed
) {
    public record QuestionAnswer(String question, String answer) {}
    public record Party(Long id, String name) {}
    public record ReportSnapshot(Long id, String title, String location, List<String> photoUrls, ReportStatus status) {}
    public record ContactExchange(
        String claimantEmail,
        String finderEmail,
        String finderPhone
    ) {}

    public static ClaimDetailResponse from(ClaimRequest c, boolean isFinder, boolean isClaimant) {
        var report = c.getFoundReport();
        var owner = report.getOwner();
        var claimant = c.getClaimant();

        // Pair questions to answers (questions snapshot from current report)
        List<String> questions = report.getVerificationQuestions();
        List<String> answers = c.getAnswers();
        List<QuestionAnswer> qa = new ArrayList<>();
        int n = Math.min(questions.size(), answers.size());
        for (int i = 0; i < n; i++) {
            qa.add(new QuestionAnswer(questions.get(i), answers.get(i)));
        }

        List<String> photoUrls = report.getPhotos().stream()
            .map(fn -> "/api/uploads/reports/" + report.getId() + "/" + fn)
            .toList();

        ContactExchange contacts = null;
        if (c.getStatus() == ClaimStatus.ACCEPTED) {
            // Honour the finder's contact preference: only expose channels they opted in to.
            ContactPreference pref = report.getContactPreference();
            String finderEmail = (pref == ContactPreference.EMAIL || pref == ContactPreference.BOTH) ? owner.getEmail() : null;
            String finderPhone = (pref == ContactPreference.PHONE || pref == ContactPreference.BOTH) ? report.getContactPhone() : null;
            contacts = new ContactExchange(claimant.getEmail(), finderEmail, finderPhone);
        }

        boolean accepted = c.getStatus() == ClaimStatus.ACCEPTED;
        return new ClaimDetailResponse(
            c.getId(),
            c.getStatus(),
            c.getCreatedAt(),
            c.getRespondedAt(),
            isFinder,
            isClaimant,
            new ReportSnapshot(report.getId(), report.getTitle(), report.getLocation(), photoUrls, report.getStatus()),
            new Party(claimant.getId(), claimant.getName()),
            new Party(owner.getId(), owner.getName()),
            qa,
            c.getRejectionReason(),
            contacts,
            accepted ? c.getFinderConfirmedAt() != null : null,
            accepted ? c.getClaimantConfirmedAt() != null : null
        );
    }
}
