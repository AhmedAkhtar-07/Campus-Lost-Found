package com.lostfound.lostfound;

import com.lostfound.auction.AuctionRepository;
import com.lostfound.auction.AuctionService;
import com.lostfound.auction.BidRepository;
import com.lostfound.auth.User;
import com.lostfound.claim.ClaimRequest;
import com.lostfound.claim.ClaimRequestRepository;
import com.lostfound.claim.ClaimStatus;
import com.lostfound.claim.RejectReason;
import com.lostfound.common.ApiException;
import com.lostfound.common.StorageService;
import com.lostfound.lostfound.dto.PagedReports;
import com.lostfound.lostfound.dto.ReportDetailResponse;
import com.lostfound.lostfound.dto.ReportDetailResponse.ReportMatch;
import com.lostfound.lostfound.dto.ReportRequest;
import com.lostfound.lostfound.dto.ReportResponse;
import com.lostfound.notification.NotificationService;
import com.lostfound.notification.NotificationType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class LostFoundService {

    private static final int MAX_PHOTOS = 5;

    private final LostFoundReportRepository reportRepository;
    private final StorageService storageService;
    private final ClaimRequestRepository claimRepository;
    private final AuctionRepository auctionRepository;
    private final BidRepository bidRepository;
    private final NotificationService notifications;

    public LostFoundService(
        LostFoundReportRepository reportRepository,
        StorageService storageService,
        ClaimRequestRepository claimRepository,
        AuctionRepository auctionRepository,
        BidRepository bidRepository,
        NotificationService notifications
    ) {
        this.reportRepository = reportRepository;
        this.storageService = storageService;
        this.claimRepository = claimRepository;
        this.auctionRepository = auctionRepository;
        this.bidRepository = bidRepository;
        this.notifications = notifications;
    }

    @Transactional
    public ReportResponse create(ReportRequest request, List<MultipartFile> files, User owner) {
        boolean isFound = request.type() == ReportType.FOUND;
        List<MultipartFile> photos = files == null ? List.of()
            : files.stream().filter(f -> f != null && !f.isEmpty()).toList();

        if (isFound && photos.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "FOUND reports require at least one photo.");
        }
        if (photos.size() > MAX_PHOTOS) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "A report can have at most " + MAX_PHOTOS + " photos.");
        }

        LostFoundReport r = new LostFoundReport();
        r.setOwner(owner);
        r.setType(request.type());
        r.setTitle(request.title().trim());
        r.setCategory(request.category());
        r.setDescription(request.description().trim());
        r.setLocation(request.location().trim());
        r.setItemDate(request.itemDate());
        r.setContactPreference(request.contactPreference());
        r.setContactPhone(normalizePhone(request));
        r.setStatus(ReportStatus.ACTIVE);

        LostFoundReport respondsTo = null;
        if (isFound) {
            r.setVerificationQuestions(validateFoundQuestions(request.verificationQuestions()));
            if (request.respondsToReportId() != null) {
                respondsTo = reportRepository.findById(request.respondsToReportId())
                    .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                        "Lost report you're responding to no longer exists."));
                if (respondsTo.getType() != ReportType.LOST) {
                    throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Can only respond to LOST reports.");
                }
                // You can't respond to your own LOST report — that's just self-matching.
                if (respondsTo.getOwner().getId().equals(owner.getId())) {
                    throw new ApiException(HttpStatus.BAD_REQUEST,
                        "You can't respond to your own LOST report.");
                }
                // The LOST report must still be open; no point responding to a cancelled/expired/returned one.
                if (respondsTo.getStatus() != ReportStatus.ACTIVE) {
                    throw new ApiException(HttpStatus.BAD_REQUEST,
                        "That LOST report is no longer active.");
                }
                // Sanity: you can't have found the item BEFORE its owner reports they lost it.
                if (request.itemDate().isBefore(respondsTo.getItemDate())) {
                    throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Found date/time cannot be before the lost date/time ("
                        + respondsTo.getItemDate() + ").");
                }
                r.setRespondsToReportId(respondsTo.getId());
            }
        }

        LostFoundReport saved = reportRepository.save(r);

        for (MultipartFile f : photos) {
            String filename = storageService.saveReportPhoto(saved.getId(), f);
            saved.getPhotos().add(filename);
        }

        if (respondsTo != null) {
            notifications.notify(
                respondsTo.getOwner(),
                NotificationType.DIRECT_RESPONSE,
                "Someone may have found your \"" + respondsTo.getTitle() + "\"",
                owner.getName() + " posted a found report in response. Open it to claim.",
                "/reports/" + saved.getId()
            );
        }

        return ReportResponse.from(saved);
    }

    private String normalizePhone(ReportRequest request) {
        boolean phoneNeeded = request.contactPreference() == ContactPreference.PHONE
                           || request.contactPreference() == ContactPreference.BOTH;
        String phone = request.contactPhone() == null ? null : request.contactPhone().trim();
        if (!phoneNeeded) return null;
        if (phone == null || phone.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "Phone number is required when contact preference includes phone.");
        }
        if (!phone.matches("\\+?\\d{7,15}")) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "Phone number must be 7–15 digits, optionally prefixed with country code.");
        }
        return phone;
    }

    /** FOUND reports require 2 or 3 verification questions. */
    private List<String> validateFoundQuestions(List<String> raw) {
        List<String> cleaned = raw == null ? List.of()
            : raw.stream().map(String::trim).filter(q -> !q.isBlank()).toList();
        if (cleaned.size() < 2 || cleaned.size() > 3) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "FOUND reports require 2 or 3 verification questions.");
        }
        return cleaned;
    }

    @Transactional
    public void adminDelete(Long id) {
        LostFoundReport r = reportRepository.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Report not found."));
        // Remove dependent claims first (FK: claim_requests.found_report_id)
        claimRepository.deleteByFoundReport_Id(id);
        // clean up files
        for (String fn : r.getPhotos()) {
            storageService.deleteReportPhoto(id, fn);
        }
        reportRepository.delete(r);
    }

    @Transactional
    public ReportResponse addPhotos(Long id, List<MultipartFile> files, User owner) {
        LostFoundReport r = mustOwn(id, owner);
        if (files == null || files.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No files uploaded.");
        }
        if (r.getPhotos().size() + files.size() > MAX_PHOTOS) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "A report can have at most " + MAX_PHOTOS + " photos.");
        }
        for (MultipartFile f : files) {
            String filename = storageService.saveReportPhoto(id, f);
            r.getPhotos().add(filename);
        }
        return ReportResponse.from(r);
    }

    @Transactional
    public ReportResponse removePhoto(Long id, String filename, User owner) {
        LostFoundReport r = mustOwn(id, owner);
        // FOUND reports must have at least one photo so claim-time verification stays useful.
        if (r.getType() == ReportType.FOUND && r.getPhotos().size() <= 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "A FOUND report must have at least one photo. Add another photo before removing this one.");
        }
        boolean removed = r.getPhotos().remove(filename);
        if (!removed) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Photo not found on this report.");
        }
        storageService.deleteReportPhoto(id, filename);
        return ReportResponse.from(r);
    }

    @Transactional(readOnly = true)
    public PagedReports list(ReportType type, ItemCategory category, ReportStatus status,
                             String q, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        Specification<LostFoundReport> spec = (root, query, cb) -> {
            List<Predicate> preds = new ArrayList<>();
            // Default: only ACTIVE reports in the public feed.
            // CLAIMED = off the market (contacts shared, awaiting handover).
            // RETURNED / CANCELLED / EXPIRED / IN_AUCTION = resolved.
            if (status != null) {
                preds.add(cb.equal(root.get("status"), status));
            } else {
                preds.add(cb.equal(root.get("status"), ReportStatus.ACTIVE));
            }
            if (type != null) preds.add(cb.equal(root.get("type"), type));
            if (category != null) preds.add(cb.equal(root.get("category"), category));
            // UC-20: hide content from blocked users on the public feed.
            preds.add(cb.equal(root.get("owner").get("accountStatus"),
                com.lostfound.auth.AccountStatus.ACTIVE));
            if (q != null && !q.isBlank()) {
                // Word-prefix match: pad each field with a leading space and look for
                // " <q>" so "pen" matches " blue pen" / " pencil" but NOT " open cafe".
                String like = "% " + q.toLowerCase().trim() + "%";
                preds.add(cb.or(
                    cb.like(cb.lower(cb.concat(cb.literal(" "), root.get("title"))), like),
                    cb.like(cb.lower(cb.concat(cb.literal(" "), root.get("description"))), like),
                    cb.like(cb.lower(cb.concat(cb.literal(" "), root.get("location"))), like)
                ));
            }
            return cb.and(preds.toArray(new Predicate[0]));
        };

        Page<ReportResponse> mapped = reportRepository.findAll(spec, pageable).map(ReportResponse::from);
        return PagedReports.from(mapped);
    }

    @Transactional(readOnly = true)
    public PagedReports listMine(User owner, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<ReportResponse> mapped = reportRepository.findByOwnerOrderByCreatedAtDesc(owner, pageable)
            .map(ReportResponse::from);
        return PagedReports.from(mapped);
    }

    @Transactional(readOnly = true)
    public ReportDetailResponse getById(Long id, User viewer) {
        LostFoundReport r = reportRepository.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Report not found."));

        Long auctionId = auctionRepository.findByFoundReport_Id(r.getId())
            .map(a -> a.getId()).orElse(null);

        boolean isOwner = viewer != null && r.getOwner().getId().equals(viewer.getId());
        if (isOwner) {
            List<ReportDetailResponse.DirectResponse> direct = List.of();
            if (r.getType() == ReportType.LOST) {
                direct = reportRepository
                    .findByRespondsToReportIdAndStatusOrderByCreatedAtDesc(r.getId(), ReportStatus.ACTIVE)
                    .stream()
                    .map(ReportDetailResponse.DirectResponse::from)
                    .toList();
            }
            List<ReportDetailResponse.IncomingClaim> incoming = List.of();
            boolean canStartAuction = false;
            ClaimRequest acceptedClaim = null;
            if (r.getType() == ReportType.FOUND) {
                incoming = claimRepository
                    .findByFoundReport_Owner_IdOrderByCreatedAtDesc(viewer.getId())
                    .stream()
                    .filter(c -> c.getFoundReport().getId().equals(r.getId()))
                    .map(ReportDetailResponse.IncomingClaim::from)
                    .toList();
                java.time.Duration age = java.time.Duration.between(r.getCreatedAt(), java.time.Instant.now());
                // Relisting allowed if the prior auction had no bids (cancelled or ended-without-winner).
                boolean noBlockingAuction = auctionRepository.findByFoundReport_Id(r.getId())
                    .map(a -> (a.getStatus() == com.lostfound.auction.AuctionStatus.CANCELLED
                        || a.getStatus() == com.lostfound.auction.AuctionStatus.ENDED)
                        && bidRepository.findByAuction_IdOrderByPlacedAtDesc(a.getId()).isEmpty())
                    .orElse(true);
                List<ClaimRequest> accepted = claimRepository.findByFoundReport_IdAndStatus(r.getId(), ClaimStatus.ACCEPTED);
                acceptedClaim = accepted.isEmpty() ? null : accepted.get(0);
                canStartAuction = r.getStatus() == ReportStatus.ACTIVE
                    && age.compareTo(AuctionService.AUCTION_ELIGIBILITY_AGE) >= 0
                    && noBlockingAuction
                    && accepted.isEmpty();
            }
            return ReportDetailResponse.forOwner(r, findMatches(r), direct, incoming, canStartAuction, auctionId, acceptedClaim);
        }

        // For non-owners: decide if they've already responded / claimed this report.
        boolean viewerHasResponded = false;
        ClaimStatus viewerClaimStatus = null;
        ClaimRequest viewerAcceptedClaim = null;
        if (viewer != null) {
            if (r.getType() == ReportType.LOST) {
                // Only count live responses — if a previous found-response was cancelled
                // or rejected, the user should be able to post a fresh one.
                viewerHasResponded = reportRepository
                    .existsByOwner_IdAndRespondsToReportIdAndStatusNotIn(
                        viewer.getId(), r.getId(),
                        List.of(ReportStatus.CANCELLED, ReportStatus.EXPIRED));
            } else if (r.getType() == ReportType.FOUND) {
                ClaimRequest viewerClaim = claimRepository
                    .findByFoundReport_IdAndClaimant_Id(r.getId(), viewer.getId())
                    .orElse(null);
                if (viewerClaim != null) {
                    viewerClaimStatus = viewerClaim.getStatus();
                    if (viewerClaimStatus == ClaimStatus.ACCEPTED) {
                        viewerAcceptedClaim = viewerClaim;
                    }
                }
            }
        }
        return ReportDetailResponse.forVisitor(r, viewerHasResponded, viewerClaimStatus, auctionId, viewerAcceptedClaim);
    }

    @Transactional
    public ReportResponse update(Long id, ReportRequest request, User currentUser) {
        LostFoundReport r = mustOwn(id, currentUser);
        if (r.getStatus() != ReportStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Cannot edit report in status " + r.getStatus());
        }
        if (r.getType() == ReportType.FOUND
            && !claimRepository.findByFoundReport_IdAndStatus(r.getId(), ClaimStatus.PENDING).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Resolve pending claims before editing this report.");
        }
        if (r.getType() == ReportType.FOUND) {
            java.time.Duration age = java.time.Duration.between(r.getCreatedAt(), java.time.Instant.now());
            if (age.compareTo(AuctionService.AUCTION_ELIGIBILITY_AGE) >= 0) {
                throw new ApiException(HttpStatus.CONFLICT,
                    "This report is now eligible for auction — editing is locked. Cancel and re-post if you need to change details.");
            }
        }
        // Type is immutable once created
        r.setTitle(request.title().trim());
        r.setCategory(request.category());
        r.setDescription(request.description().trim());
        r.setLocation(request.location().trim());
        r.setItemDate(request.itemDate());
        r.setContactPreference(request.contactPreference());
        r.setContactPhone(normalizePhone(request));
        if (r.getType() == ReportType.FOUND) {
            r.setVerificationQuestions(validateFoundQuestions(request.verificationQuestions()));
        }
        return ReportResponse.from(r);
    }

    /** UC-07: owner manually marks their LOST report as expired. */
    @Transactional
    public ReportResponse markExpired(Long id, User owner) {
        LostFoundReport r = mustOwn(id, owner);
        if (r.getType() != ReportType.LOST) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "Only LOST reports can be marked expired. FOUND reports go to auction or cancellation.");
        }
        if (r.getStatus() != ReportStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Only ACTIVE LOST reports can be expired (current: " + r.getStatus() + ").");
        }
        r.setStatus(ReportStatus.EXPIRED);
        return ReportResponse.from(r);
    }

    /**
     * UC-07 alt step 8: scheduler auto-expires stale LOST reports older than the threshold.
     * Runs hourly. FOUND reports are NOT touched — they have the auction path instead.
     */
    @org.springframework.scheduling.annotation.Scheduled(fixedRate = 3_600_000L) // every 1 hour
    @Transactional
    public void autoExpireStaleLostReports() {
        java.time.Instant cutoff = java.time.Instant.now().minus(java.time.Duration.ofDays(LOST_REPORT_EXPIRY_DAYS));
        List<LostFoundReport> stale = reportRepository.findAll().stream()
            .filter(r -> r.getType() == ReportType.LOST)
            .filter(r -> r.getStatus() == ReportStatus.ACTIVE)
            .filter(r -> r.getCreatedAt() != null && r.getCreatedAt().isBefore(cutoff))
            .toList();
        for (LostFoundReport r : stale) {
            r.setStatus(ReportStatus.EXPIRED);
            notifications.notify(r.getOwner(), NotificationType.REPORT_EXPIRED,
                "Your lost report expired: \"" + r.getTitle() + "\"",
                "It's been " + LOST_REPORT_EXPIRY_DAYS + " days. Re-post if you still need it.",
                "/reports/" + r.getId());
        }
    }

    /** UC-07 alt: how long a LOST report can sit ACTIVE before auto-expiry. */
    public static final int LOST_REPORT_EXPIRY_DAYS = 30;

    @Transactional
    public ReportResponse updateStatus(Long id, ReportStatus newStatus, User currentUser) {
        LostFoundReport r = mustOwn(id, currentUser);
        ReportStatus previous = r.getStatus();

        // FOUND-with-claim flows now use the parallel handover endpoints, not this PATCH.
        // This endpoint stays for: LOST recovery, cancellation at any stage.
        if (r.getType() == ReportType.FOUND && newStatus == ReportStatus.RETURNED) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Use the handover confirmation endpoints for FOUND items, not direct status update.");
        }

        validateTransition(previous, newStatus);
        r.setStatus(newStatus);

        // Notify accepted claimant on cancellation while a handover was in progress
        // AND close out the open ACCEPTED claim row so it doesn't dangle on MyClaims.
        if ((previous == ReportStatus.CLAIMED || previous == ReportStatus.AWAITING_RECEIPT)
            && newStatus == ReportStatus.CANCELLED) {
            claimRepository
                .findByFoundReport_IdAndStatus(r.getId(), ClaimStatus.ACCEPTED)
                .stream().findFirst().ifPresent(accepted -> {
                    accepted.setStatus(ClaimStatus.REJECTED);
                    accepted.setRejectionReason(RejectReason.OTHER);
                    accepted.setRespondedAt(java.time.Instant.now());
                    notifications.notify(accepted.getClaimant(),
                        NotificationType.REPORT_CANCELLED,
                        "Cancelled: \"" + r.getTitle() + "\"",
                        "The finder cancelled this report.",
                        "/claims/" + accepted.getId());
                });
        }

        return ReportResponse.from(r);
    }

    /**
     * Parallel two-sided handover. Either party (finder or claimant) can confirm independently
     * in any order. The report transitions:
     *   CLAIMED  → AWAITING_RECEIPT  (when first party confirms)
     *   AWAITING_RECEIPT → RETURNED  (when second party confirms — handover complete)
     */
    @Transactional
    public ReportResponse confirmHandover(Long reportId, User actor, boolean asFinder) {
        LostFoundReport r = reportRepository.findById(reportId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Report not found."));
        if (r.getType() != ReportType.FOUND) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "Handover confirmation only applies to FOUND reports.");
        }
        if (r.getStatus() != ReportStatus.CLAIMED && r.getStatus() != ReportStatus.AWAITING_RECEIPT) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Handover can only be confirmed while the report is CLAIMED or AWAITING_RECEIPT.");
        }
        ClaimRequest accepted = claimRepository
            .findByFoundReport_IdAndStatus(r.getId(), ClaimStatus.ACCEPTED)
            .stream().findFirst()
            .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT,
                "No accepted claim found for this report."));

        if (asFinder) {
            if (!r.getOwner().getId().equals(actor.getId())) {
                throw new ApiException(HttpStatus.FORBIDDEN,
                    "Only the finder (report owner) can confirm handover.");
            }
            if (accepted.getFinderConfirmedAt() != null) {
                throw new ApiException(HttpStatus.CONFLICT, "You already confirmed the handover.");
            }
            accepted.setFinderConfirmedAt(java.time.Instant.now());
        } else {
            if (!accepted.getClaimant().getId().equals(actor.getId())) {
                throw new ApiException(HttpStatus.FORBIDDEN,
                    "Only the accepted claimant can confirm receipt.");
            }
            if (accepted.getClaimantConfirmedAt() != null) {
                throw new ApiException(HttpStatus.CONFLICT, "You already confirmed receipt.");
            }
            accepted.setClaimantConfirmedAt(java.time.Instant.now());
        }

        boolean bothDone = accepted.getFinderConfirmedAt() != null
                        && accepted.getClaimantConfirmedAt() != null;
        if (bothDone) {
            r.setStatus(ReportStatus.RETURNED);
            User otherParty = asFinder ? accepted.getClaimant() : r.getOwner();
            notifications.notify(otherParty,
                NotificationType.REPORT_RETURNED,
                "Completed: \"" + r.getTitle() + "\"",
                actor.getName() + " also confirmed. Handover is now complete.",
                asFinder ? ("/claims/" + accepted.getId()) : ("/reports/" + r.getId()));
        } else {
            r.setStatus(ReportStatus.AWAITING_RECEIPT);
            User otherParty = asFinder ? accepted.getClaimant() : r.getOwner();
            String title = asFinder
                ? "Confirm receipt: \"" + r.getTitle() + "\""
                : "Confirm handover: \"" + r.getTitle() + "\"";
            String body = asFinder
                ? "The finder marked this as handed over. Confirm you've received it to close the loop."
                : "The claimant marked this as received. Confirm you've handed it over to close the loop.";
            notifications.notify(otherParty,
                NotificationType.HANDOVER_PENDING_CONFIRMATION,
                title, body,
                asFinder ? ("/claims/" + accepted.getId()) : ("/reports/" + r.getId()));
        }
        return ReportResponse.from(r);
    }

    private void validateTransition(ReportStatus current, ReportStatus next) {
        // Allowed transitions:
        //   ACTIVE            → RETURNED         (LOST resolved manually by owner)
        //   ACTIVE            → CANCELLED        (owner withdraws)
        //   CLAIMED           → AWAITING_RECEIPT (finder marks FOUND as handed over; claimant must confirm)
        //   CLAIMED           → RETURNED         (LOST flow direct close, no claimant confirmation needed)
        //   CLAIMED           → CANCELLED        (accepted claim fell through)
        //   AWAITING_RECEIPT  → CANCELLED        (handover fell through after finder marked it)
        //   AWAITING_RECEIPT  → RETURNED  is done via confirmReceiptAsClaimant, not this path.
        boolean ok =
            (current == ReportStatus.ACTIVE
                && (next == ReportStatus.RETURNED || next == ReportStatus.CANCELLED))
         || (current == ReportStatus.CLAIMED
                && (next == ReportStatus.AWAITING_RECEIPT
                 || next == ReportStatus.RETURNED
                 || next == ReportStatus.CANCELLED))
         || (current == ReportStatus.AWAITING_RECEIPT
                && next == ReportStatus.CANCELLED);
        if (!ok) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Status transition " + current + " → " + next + " is not allowed.");
        }
    }

    private LostFoundReport mustOwn(Long id, User user) {
        LostFoundReport r = reportRepository.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Report not found."));
        if (!r.getOwner().getId().equals(user.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only modify your own reports.");
        }
        return r;
    }

    /** Simple matcher: opposite-type, same category, ACTIVE; scored by keyword overlap. */
    private List<ReportMatch> findMatches(LostFoundReport r) {
        ReportType opposite = r.getType() == ReportType.LOST ? ReportType.FOUND : ReportType.LOST;
        List<LostFoundReport> candidates = reportRepository
            .findTop20ByTypeAndCategoryAndStatusAndIdNotAndOwnerIdNot(
                opposite, r.getCategory(), ReportStatus.ACTIVE, r.getId(), r.getOwner().getId()
            );
        Set<String> tokens = tokens(r.getTitle() + " " + r.getDescription());
        return candidates.stream()
            // Date-ordering sanity: an item can only be FOUND on or after it was LOST.
            .filter(c -> r.getType() == ReportType.LOST
                ? !c.getItemDate().isBefore(r.getItemDate())   // FOUND candidate ≥ LOST anchor
                : !c.getItemDate().isAfter(r.getItemDate()))   // LOST candidate ≤ FOUND anchor
            .map(c -> {
                Set<String> ctok = tokens(c.getTitle() + " " + c.getDescription());
                int score = (int) ctok.stream().filter(tokens::contains).count();
                String snippet = c.getDescription().length() > 120
                    ? c.getDescription().substring(0, 120) + "…"
                    : c.getDescription();
                return new ReportMatch(c.getId(), c.getTitle(), c.getLocation(), snippet, score);
            })
            .filter(m -> m.score() > 0)
            .sorted(Comparator.comparingInt(ReportMatch::score).reversed())
            .limit(5)
            .collect(Collectors.toList());
    }

    private static final Set<String> STOP_WORDS = Set.of(
        "a","an","the","and","or","of","to","in","on","at","is","was","my","i",
        "this","that","with","for","near","by","from","it","its","as","be","have","has"
    );

    private static Set<String> tokens(String text) {
        if (text == null) return Set.of();
        return java.util.Arrays.stream(text.toLowerCase().split("[^a-z0-9]+"))
            .filter(s -> s.length() >= 3 && !STOP_WORDS.contains(s))
            .collect(Collectors.toCollection(HashSet::new));
    }
}
