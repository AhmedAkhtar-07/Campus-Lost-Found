package com.lostfound.lostfound;

import com.lostfound.auction.AuctionRepository;
import com.lostfound.auction.AuctionService;
import com.lostfound.auction.BidRepository;
import com.lostfound.auth.User;
import com.lostfound.claim.ClaimRequest;
import com.lostfound.claim.ClaimRequestRepository;
import com.lostfound.claim.ClaimStatus;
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
    public ReportResponse create(ReportRequest request, User owner) {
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
        if (request.type() == ReportType.FOUND) {
            r.setVerificationQuestions(validateFoundQuestions(request.verificationQuestions()));
            if (request.respondsToReportId() != null) {
                respondsTo = reportRepository.findById(request.respondsToReportId())
                    .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                        "Lost report you're responding to no longer exists."));
                if (respondsTo.getType() != ReportType.LOST) {
                    throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Can only respond to LOST reports.");
                }
                r.setRespondsToReportId(respondsTo.getId());
            }
        }

        LostFoundReport saved = reportRepository.save(r);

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
        if (!phone.matches("\\d{11}")) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "Phone number must be exactly 11 digits (numbers only).");
        }
        return phone;
    }

    /** FOUND reports require at least 1 verification question, up to 3. */
    private List<String> validateFoundQuestions(List<String> raw) {
        List<String> cleaned = raw == null ? List.of()
            : raw.stream().map(String::trim).filter(q -> !q.isBlank()).toList();
        if (cleaned.isEmpty() || cleaned.size() > 3) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "FOUND reports require between 1 and 3 verification questions.");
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
            if (q != null && !q.isBlank()) {
                String like = "%" + q.toLowerCase().trim() + "%";
                preds.add(cb.or(
                    cb.like(cb.lower(root.get("title")), like),
                    cb.like(cb.lower(root.get("description")), like),
                    cb.like(cb.lower(root.get("location")), like)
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
            if (r.getType() == ReportType.FOUND) {
                incoming = claimRepository
                    .findByFoundReport_Owner_IdOrderByCreatedAtDesc(viewer.getId())
                    .stream()
                    .filter(c -> c.getFoundReport().getId().equals(r.getId()))
                    .map(ReportDetailResponse.IncomingClaim::from)
                    .toList();
                long days = java.time.Duration.between(r.getCreatedAt(), java.time.Instant.now()).toDays();
                // Relisting allowed if the prior auction had no bids (cancelled or ended-without-winner).
                boolean noBlockingAuction = auctionRepository.findByFoundReport_Id(r.getId())
                    .map(a -> (a.getStatus() == com.lostfound.auction.AuctionStatus.CANCELLED
                        || a.getStatus() == com.lostfound.auction.AuctionStatus.ENDED)
                        && bidRepository.findByAuction_IdOrderByPlacedAtDesc(a.getId()).isEmpty())
                    .orElse(true);
                canStartAuction = r.getStatus() == ReportStatus.ACTIVE
                    && days >= AuctionService.AUCTION_ELIGIBILITY_DAYS
                    && noBlockingAuction
                    && claimRepository.findByFoundReport_IdAndStatus(r.getId(), ClaimStatus.ACCEPTED).isEmpty();
            }
            return ReportDetailResponse.forOwner(r, findMatches(r), direct, incoming, canStartAuction, auctionId);
        }

        // For non-owners: decide if they've already responded / claimed this report.
        boolean viewerHasResponded = false;
        ClaimStatus viewerClaimStatus = null;
        if (viewer != null) {
            if (r.getType() == ReportType.LOST) {
                viewerHasResponded = reportRepository
                    .existsByOwner_IdAndRespondsToReportId(viewer.getId(), r.getId());
            } else if (r.getType() == ReportType.FOUND) {
                viewerClaimStatus = claimRepository
                    .findByFoundReport_IdAndClaimant_Id(r.getId(), viewer.getId())
                    .map(ClaimRequest::getStatus)
                    .orElse(null);
            }
        }
        return ReportDetailResponse.forVisitor(r, viewerHasResponded, viewerClaimStatus, auctionId);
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
            long days = java.time.Duration.between(r.getCreatedAt(), java.time.Instant.now()).toDays();
            if (days >= AuctionService.AUCTION_ELIGIBILITY_DAYS) {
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

    @Transactional
    public ReportResponse updateStatus(Long id, ReportStatus newStatus, User currentUser) {
        LostFoundReport r = mustOwn(id, currentUser);
        ReportStatus previous = r.getStatus();
        validateTransition(previous, newStatus);
        r.setStatus(newStatus);

        // Notify the accepted claimant when a CLAIMED report is handed over or cancelled.
        if (previous == ReportStatus.CLAIMED &&
            (newStatus == ReportStatus.RETURNED || newStatus == ReportStatus.CANCELLED)) {
            claimRepository
                .findByFoundReport_IdAndStatus(r.getId(), ClaimStatus.ACCEPTED)
                .stream().findFirst().ifPresent(accepted -> {
                    NotificationType t = newStatus == ReportStatus.RETURNED
                        ? NotificationType.REPORT_RETURNED
                        : NotificationType.REPORT_CANCELLED;
                    String title = newStatus == ReportStatus.RETURNED
                        ? "Handed over: \"" + r.getTitle() + "\""
                        : "Cancelled: \"" + r.getTitle() + "\"";
                    String body = newStatus == ReportStatus.RETURNED
                        ? "The finder marked this item as handed over to you."
                        : "The finder cancelled this report.";
                    notifications.notify(accepted.getClaimant(), t, title, body,
                        "/claims/" + accepted.getId());
                });
        }

        return ReportResponse.from(r);
    }

    private void validateTransition(ReportStatus current, ReportStatus next) {
        // Allowed transitions:
        //   ACTIVE  → RETURNED  (item resolved manually)
        //   ACTIVE  → CANCELLED (owner withdraws)
        //   CLAIMED → RETURNED  (claim accepted, item handed over)
        //   CLAIMED → CANCELLED (accepted claim fell through)
        // IN_AUCTION / EXPIRED reserved for later slices.
        boolean ok =
            (current == ReportStatus.ACTIVE
                && (next == ReportStatus.RETURNED || next == ReportStatus.CANCELLED))
         || (current == ReportStatus.CLAIMED
                && (next == ReportStatus.RETURNED || next == ReportStatus.CANCELLED));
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
