package com.lostfound.lostfound.dto;

import com.lostfound.claim.ClaimRequest;
import com.lostfound.claim.ClaimStatus;
import com.lostfound.claim.RejectReason;
import com.lostfound.lostfound.ContactPreference;
import com.lostfound.lostfound.LostFoundReport;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public record ReportDetailResponse(
    ReportResponse report,
    boolean isOwner,
    boolean viewerHasResponded,
    /** Null if viewer has no claim on this FOUND report; otherwise PENDING/ACCEPTED/REJECTED. */
    ClaimStatus viewerClaimStatus,
    /** Convenience: viewer is the accepted claimant (contact details live on the claim page). */
    boolean viewerIsAcceptedClaimant,
    List<String> verificationQuestions,
    /** Keyword-based match suggestions (opposite type, same category). Owner-only. */
    List<ReportMatch> matches,
    /** FOUND reports posted explicitly in response to this LOST (via 'I have this' CTA). Owner-only. */
    List<DirectResponse> directResponses,
    /** Claims on this FOUND report. Owner-only (finder side). */
    List<IncomingClaim> incomingClaims,
    /** True when owner can move this FOUND to auction (≥10 days, ACTIVE, no accepted claim, no existing auction). Owner-only. */
    boolean canStartAuction,
    /** Set if this report has an auction (open or completed). */
    Long auctionId,
    String contactEmail,
    String contactPhone,
    /** Two-sided handover state (set only on CLAIMED/AWAITING_RECEIPT FOUND reports for the two parties). */
    Boolean finderConfirmed,
    Boolean claimantConfirmed,
    Long acceptedClaimId
) {
    public record ReportMatch(Long id, String title, String location, String snippet, int score) {}

    public record DirectResponse(
        Long id, String title, String location, String responderName, String thumbnailUrl
    ) {
        public static DirectResponse from(LostFoundReport r) {
            String thumb = r.getPhotos().isEmpty()
                ? null
                : "/api/uploads/reports/" + r.getId() + "/" + r.getPhotos().get(0);
            return new DirectResponse(
                r.getId(), r.getTitle(), r.getLocation(), r.getOwner().getName(), thumb
            );
        }
    }

    public record QuestionAnswer(String question, String answer) {}

    public record IncomingClaim(
        Long id,
        String claimantName,
        ClaimStatus status,
        Instant createdAt,
        List<QuestionAnswer> qa,
        RejectReason rejectionReason,
        /** Claimant's email — only present once status is ACCEPTED so the finder can reach out. */
        String claimantEmail
    ) {
        public static IncomingClaim from(ClaimRequest c) {
            List<String> questions = c.getFoundReport().getVerificationQuestions();
            List<String> answers = c.getAnswers();
            List<QuestionAnswer> qa = new ArrayList<>();
            int n = Math.min(questions.size(), answers.size());
            for (int i = 0; i < n; i++) {
                qa.add(new QuestionAnswer(questions.get(i), answers.get(i)));
            }
            String email = c.getStatus() == ClaimStatus.ACCEPTED ? c.getClaimant().getEmail() : null;
            return new IncomingClaim(
                c.getId(),
                c.getClaimant().getName(),
                c.getStatus(),
                c.getCreatedAt(),
                qa,
                c.getRejectionReason(),
                email
            );
        }
    }

    /** Honour the report's contact preference — never leak a channel the owner opted out of. */
    private static String emailIfPref(LostFoundReport r) {
        ContactPreference p = r.getContactPreference();
        return (p == ContactPreference.EMAIL || p == ContactPreference.BOTH) ? r.getOwner().getEmail() : null;
    }
    private static String phoneIfPref(LostFoundReport r) {
        ContactPreference p = r.getContactPreference();
        return (p == ContactPreference.PHONE || p == ContactPreference.BOTH) ? r.getContactPhone() : null;
    }

    public static ReportDetailResponse forOwner(
        LostFoundReport r,
        List<ReportMatch> matches,
        List<DirectResponse> directResponses,
        List<IncomingClaim> incomingClaims,
        boolean canStartAuction,
        Long auctionId,
        ClaimRequest acceptedClaim
    ) {
        return new ReportDetailResponse(
            ReportResponse.from(r),
            true, false, null, false,
            r.getVerificationQuestions(),
            matches,
            directResponses,
            incomingClaims,
            canStartAuction,
            auctionId,
            emailIfPref(r),
            phoneIfPref(r),
            acceptedClaim == null ? null : acceptedClaim.getFinderConfirmedAt() != null,
            acceptedClaim == null ? null : acceptedClaim.getClaimantConfirmedAt() != null,
            acceptedClaim == null ? null : acceptedClaim.getId()
        );
    }

    public static ReportDetailResponse forVisitor(
        LostFoundReport r,
        boolean viewerHasResponded,
        ClaimStatus viewerClaimStatus,
        Long auctionId,
        ClaimRequest viewerAcceptedClaim
    ) {
        boolean accepted = viewerClaimStatus == ClaimStatus.ACCEPTED;
        return new ReportDetailResponse(
            ReportResponse.from(r),
            false,
            viewerHasResponded,
            viewerClaimStatus,
            accepted,
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            false,
            auctionId,
            accepted ? emailIfPref(r) : null,
            accepted ? phoneIfPref(r) : null,
            viewerAcceptedClaim == null ? null : viewerAcceptedClaim.getFinderConfirmedAt() != null,
            viewerAcceptedClaim == null ? null : viewerAcceptedClaim.getClaimantConfirmedAt() != null,
            viewerAcceptedClaim == null ? null : viewerAcceptedClaim.getId()
        );
    }
}
