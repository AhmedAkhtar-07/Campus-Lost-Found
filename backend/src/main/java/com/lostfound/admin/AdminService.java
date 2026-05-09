package com.lostfound.admin;

import com.lostfound.admin.dto.AdminUserDetail;
import com.lostfound.admin.dto.AdminUserResponse;
import com.lostfound.admin.dto.AnalyticsResponse;
import com.lostfound.auction.Auction;
import com.lostfound.auction.AuctionRepository;
import com.lostfound.auction.AuctionStatus;
import com.lostfound.auction.Bid;
import com.lostfound.auction.BidRepository;
import com.lostfound.auction.Payment;
import com.lostfound.auction.PaymentRepository;
import com.lostfound.auction.PaymentStatus;
import com.lostfound.auth.AccountStatus;
import com.lostfound.auth.User;
import com.lostfound.auth.UserRepository;
import com.lostfound.auth.UserRole;
import com.lostfound.barter.BarterListing;
import com.lostfound.barter.BarterListingRepository;
import com.lostfound.barter.BarterListingStatus;
import com.lostfound.barter.BarterOffer;
import com.lostfound.barter.BarterOfferRepository;
import com.lostfound.claim.ClaimRequest;
import com.lostfound.claim.ClaimRequestRepository;
import com.lostfound.common.ApiException;
import com.lostfound.common.StorageService;
import com.lostfound.lostfound.ItemCategory;
import com.lostfound.lostfound.LostFoundReport;
import com.lostfound.lostfound.LostFoundReportRepository;
import com.lostfound.lostfound.ReportStatus;
import com.lostfound.lostfound.ReportType;
import com.lostfound.lostfound.dto.PagedReports;
import com.lostfound.lostfound.dto.ReportResponse;
import com.lostfound.notification.NotificationService;
import com.lostfound.notification.NotificationType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import java.util.ArrayList;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AdminService {

    private final UserRepository userRepo;
    private final LostFoundReportRepository reportRepo;
    private final ClaimRequestRepository claimRepo;
    private final AuctionRepository auctionRepo;
    private final PaymentRepository paymentRepo;
    private final BarterListingRepository barterRepo;
    private final BarterOfferRepository offerRepo;
    private final BidRepository bidRepo;
    private final NotificationService notifications;
    private final StorageService storage;
    private final ModerationLogService moderationLog;

    public AdminService(
        UserRepository userRepo,
        LostFoundReportRepository reportRepo,
        ClaimRequestRepository claimRepo,
        AuctionRepository auctionRepo,
        PaymentRepository paymentRepo,
        BarterListingRepository barterRepo,
        BarterOfferRepository offerRepo,
        BidRepository bidRepo,
        NotificationService notifications,
        StorageService storage,
        ModerationLogService moderationLog
    ) {
        this.userRepo = userRepo;
        this.reportRepo = reportRepo;
        this.claimRepo = claimRepo;
        this.auctionRepo = auctionRepo;
        this.paymentRepo = paymentRepo;
        this.barterRepo = barterRepo;
        this.offerRepo = offerRepo;
        this.bidRepo = bidRepo;
        this.notifications = notifications;
        this.storage = storage;
        this.moderationLog = moderationLog;
    }

    @Transactional(readOnly = true)
    public Page<AdminUserResponse> listUsers(String q, AccountStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
            Sort.by(Sort.Direction.DESC, "joinDate"));
        Specification<User> spec = (root, cq, cb) -> {
            List<Predicate> preds = new java.util.ArrayList<>();
            if (status != null) preds.add(cb.equal(root.get("accountStatus"), status));
            if (q != null && !q.isBlank()) {
                String like = "%" + q.toLowerCase().trim() + "%";
                preds.add(cb.or(
                    cb.like(cb.lower(root.get("name")), like),
                    cb.like(cb.lower(root.get("email")), like)
                ));
            }
            return cb.and(preds.toArray(new Predicate[0]));
        };
        // UC-20 step 2: list shows status, join date, and activity metrics —
        // counts of reports/barters/auctions per user.
        Page<User> users = userRepo.findAll(spec, pageable);
        Map<Long, Long> reportCounts = new HashMap<>();
        Map<Long, Long> barterCounts = new HashMap<>();
        Map<Long, Long> auctionCounts = new HashMap<>();
        for (User u : users.getContent()) {
            reportCounts.put(u.getId(), (long) reportRepo.findByOwner_IdOrderByCreatedAtDesc(u.getId()).size());
            barterCounts.put(u.getId(), (long) barterRepo.findByOwner_IdOrderByCreatedAtDesc(u.getId()).size());
            auctionCounts.put(u.getId(), (long) auctionRepo.findByFinder_IdOrderByStartsAtDesc(u.getId()).size());
        }
        return users.map(u -> AdminUserResponse.from(u,
            reportCounts.getOrDefault(u.getId(), 0L),
            barterCounts.getOrDefault(u.getId(), 0L),
            auctionCounts.getOrDefault(u.getId(), 0L)));
    }

    /** UC-19 alt 7-8: surface active related activity for admin's pre-delete warning. */
    @Transactional(readOnly = true)
    public Map<String, Object> contentActivity(String kind, Long id) {
        Map<String, Object> out = new HashMap<>();
        switch (kind) {
            case "reports" -> {
                LostFoundReport r = reportRepo.findById(id)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Report not found."));
                long pendingClaims = claimRepo.findByFoundReport_IdAndStatus(id, com.lostfound.claim.ClaimStatus.PENDING).size();
                long acceptedClaims = claimRepo.findByFoundReport_IdAndStatus(id, com.lostfound.claim.ClaimStatus.ACCEPTED).size();
                boolean inAuction = auctionRepo.findByFoundReport_Id(id)
                    .map(a -> a.getStatus() == AuctionStatus.LIVE || a.getStatus() == AuctionStatus.ENDED || a.getStatus() == AuctionStatus.PAID)
                    .orElse(false);
                out.put("status", r.getStatus().name());
                out.put("pendingClaims", pendingClaims);
                out.put("acceptedClaims", acceptedClaims);
                out.put("inAuction", inAuction);
                StringBuilder summary = new StringBuilder();
                if (pendingClaims > 0) summary.append(pendingClaims).append(" pending claim").append(pendingClaims > 1 ? "s" : "");
                if (acceptedClaims > 0) {
                    if (summary.length() > 0) summary.append(", ");
                    summary.append(acceptedClaims).append(" accepted claim").append(acceptedClaims > 1 ? "s" : "");
                }
                if (inAuction) {
                    if (summary.length() > 0) summary.append(", ");
                    summary.append("linked to a live auction");
                }
                out.put("summary", summary.toString());
            }
            case "barters" -> {
                BarterListing l = barterRepo.findById(id)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Barter listing not found."));
                long pendingOffers = offerRepo.findByListing_IdAndStatus(id, com.lostfound.barter.BarterOfferStatus.PENDING).size();
                long acceptedOffers = offerRepo.findByListing_IdAndStatus(id, com.lostfound.barter.BarterOfferStatus.ACCEPTED).size();
                out.put("status", l.getStatus().name());
                out.put("pendingOffers", pendingOffers);
                out.put("acceptedOffers", acceptedOffers);
                StringBuilder summary = new StringBuilder();
                if (pendingOffers > 0) summary.append(pendingOffers).append(" pending offer").append(pendingOffers > 1 ? "s" : "");
                if (acceptedOffers > 0) {
                    if (summary.length() > 0) summary.append(", ");
                    summary.append(acceptedOffers).append(" accepted offer").append(acceptedOffers > 1 ? "s" : "");
                }
                out.put("summary", summary.toString());
            }
            case "auctions" -> {
                Auction a = auctionRepo.findById(id)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Auction not found."));
                long bidCount = bidRepo.findByAuction_IdOrderByPlacedAtDesc(id).size();
                boolean paid = paymentRepo.findByAuction_Id(id)
                    .map(p -> p.getStatus() == com.lostfound.auction.PaymentStatus.COMPLETED).orElse(false);
                out.put("status", a.getStatus().name());
                out.put("bidCount", bidCount);
                out.put("paid", paid);
                StringBuilder summary = new StringBuilder();
                if (bidCount > 0) summary.append(bidCount).append(" bid").append(bidCount > 1 ? "s" : "");
                if (paid) {
                    if (summary.length() > 0) summary.append(", ");
                    summary.append("payment completed");
                } else if (a.getStatus() == AuctionStatus.LIVE) {
                    if (summary.length() == 0) summary.append("auction is live");
                }
                out.put("summary", summary.toString());
            }
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "Unknown kind: " + kind);
        }
        return out;
    }

    /** UC-20 alt step 6: most recent BLOCK_USER log entry for a given user. */
    @Transactional(readOnly = true)
    public Map<String, Object> latestBlockInfo(Long userId) {
        ModerationLog entry = moderationLog.latestFor(ModerationActionKind.BLOCK_USER, userId);
        if (entry == null) return Map.of();
        Map<String, Object> out = new HashMap<>();
        out.put("adminName", entry.getAdminName());
        out.put("adminId", entry.getAdminId());
        out.put("blockedAt", entry.getCreatedAt());
        out.put("reason", entry.getReason() == null ? "" : entry.getReason());
        return out;
    }

    @Transactional(readOnly = true)
    public AdminUserDetail userDetail(Long id) {
        User u = userRepo.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
        long reports = reportRepo.findByOwner_IdOrderByCreatedAtDesc(u.getId()).size();
        long barters = barterRepo.findByOwner_IdOrderByCreatedAtDesc(u.getId()).size();
        long auctions = auctionRepo.findByFinder_IdOrderByStartsAtDesc(u.getId()).size();
        long bids = bidRepo.findByBidder_IdOrderByPlacedAtDesc(u.getId()).size();
        long claims = claimRepo.findByClaimant_IdOrderByCreatedAtDesc(u.getId()).size();
        long flags = notifications.countByType(u.getId(),
                com.lostfound.notification.NotificationType.ADMIN_CONTENT_REMOVED)
            + notifications.countByType(u.getId(),
                com.lostfound.notification.NotificationType.ADMIN_ACCOUNT_BLOCKED);
        return new AdminUserDetail(
            u.getId(), u.getName(), u.getEmail(), u.getRole(),
            u.getAccountStatus(), u.getJoinDate(),
            reports, barters, auctions, bids, claims, flags
        );
    }

    @Transactional
    public AdminUserResponse setAccountStatus(Long userId, AccountStatus newStatus, String reason, User admin) {
        User u = userRepo.findById(userId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
        if (u.getRole() == UserRole.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Cannot change status of an admin account.");
        }
        if (u.getId().equals(admin.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot change your own status.");
        }
        AccountStatus previous = u.getAccountStatus();
        u.setAccountStatus(newStatus);
        if (newStatus == AccountStatus.BLOCKED) {
            String msg = (reason == null || reason.isBlank()) ? "No reason provided." : reason.trim();
            // UC-20 step 12: spec wording — "Your account has been blocked. Contact support to appeal."
            notifications.notify(u, NotificationType.ADMIN_ACCOUNT_BLOCKED,
                "Your account has been blocked",
                "Your account has been blocked. Contact support to appeal. Reason: " + msg, "/");
            moderationLog.log(ModerationActionKind.BLOCK_USER, u.getId(),
                "User " + u.getName() + " (" + u.getEmail() + ")", admin, msg);
        } else {
            notifications.notify(u, NotificationType.ADMIN_ACCOUNT_UNBLOCKED,
                "Your account has been restored",
                "Your account has been reactivated. You can sign in and post again.", "/");
            if (previous == AccountStatus.BLOCKED) {
                moderationLog.log(ModerationActionKind.UNBLOCK_USER, u.getId(),
                    "User " + u.getName() + " (" + u.getEmail() + ")", admin, null);
            }
        }
        return AdminUserResponse.from(u,
            reportRepo.findByOwner_IdOrderByCreatedAtDesc(u.getId()).size(),
            barterRepo.findByOwner_IdOrderByCreatedAtDesc(u.getId()).size(),
            auctionRepo.findByFinder_IdOrderByStartsAtDesc(u.getId()).size());
    }

    @Transactional
    public void deleteReport(Long id, String reason, User admin) {
        LostFoundReport r = reportRepo.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Report not found."));
        User owner = r.getOwner();
        String title = r.getTitle();
        // UC-19 post-cond: notify non-rejected claimants before their claims get cascaded out.
        java.util.Set<Long> notifiedClaimants = new java.util.HashSet<>();
        for (com.lostfound.claim.ClaimRequest c : claimRepo.findByFoundReport_IdAndStatus(id, com.lostfound.claim.ClaimStatus.PENDING)) {
            if (notifiedClaimants.add(c.getClaimant().getId())) {
                notifications.notify(c.getClaimant(), NotificationType.ADMIN_CONTENT_REMOVED,
                    "Report removed: \"" + title + "\"",
                    "An admin removed the report you submitted a claim on. Reason: "
                        + (reason == null || reason.isBlank() ? "No reason provided." : reason.trim()),
                    "/me/claims");
            }
        }
        for (com.lostfound.claim.ClaimRequest c : claimRepo.findByFoundReport_IdAndStatus(id, com.lostfound.claim.ClaimStatus.ACCEPTED)) {
            if (notifiedClaimants.add(c.getClaimant().getId())) {
                notifications.notify(c.getClaimant(), NotificationType.ADMIN_CONTENT_REMOVED,
                    "Report removed: \"" + title + "\"",
                    "An admin removed the report your accepted claim was on. Reason: "
                        + (reason == null || reason.isBlank() ? "No reason provided." : reason.trim()),
                    "/me/claims");
            }
        }
        // Cancel any auction on this report first to clear the FK — also notify bidders.
        auctionRepo.findByFoundReport_Id(id).ifPresent(a -> {
            java.util.Set<Long> notifiedBidders = new java.util.HashSet<>();
            for (Bid bid : bidRepo.findByAuction_IdOrderByPlacedAtDesc(a.getId())) {
                if (notifiedBidders.add(bid.getBidder().getId())) {
                    notifications.notify(bid.getBidder(), NotificationType.ADMIN_CONTENT_REMOVED,
                        "Auction removed: \"" + title + "\"",
                        "An admin removed an auction you bid on. Reason: "
                            + (reason == null || reason.isBlank() ? "No reason provided." : reason.trim()),
                        "/me/auctions");
                }
            }
            bidRepo.findByAuction_IdOrderByPlacedAtDesc(a.getId()).forEach(bidRepo::delete);
            paymentRepo.findByAuction_Id(a.getId()).ifPresent(paymentRepo::delete);
            auctionRepo.delete(a);
        });
        claimRepo.deleteByFoundReport_Id(id);
        for (String fn : r.getPhotos()) storage.deleteReportPhoto(id, fn);
        reportRepo.delete(r);
        notifyContentRemoved(owner, "report", title, reason);
        moderationLog.log(ModerationActionKind.DELETE_REPORT, id,
            "Report '" + title + "'", admin, reason);
    }

    @Transactional
    public void deleteBarter(Long id, String reason, User admin) {
        BarterListing l = barterRepo.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Barter listing not found."));
        User owner = l.getOwner();
        String title = l.getTitle();
        // UC-19 post-cond: notify "relevant users" — pending/accepted offerers lose their offer when the listing dies.
        java.util.Set<Long> notifiedOfferers = new java.util.HashSet<>();
        for (BarterOffer o : offerRepo.findByListing_IdOrderByCreatedAtDesc(l.getId())) {
            if (o.getStatus() != com.lostfound.barter.BarterOfferStatus.REJECTED
                && o.getStatus() != com.lostfound.barter.BarterOfferStatus.WITHDRAWN
                && notifiedOfferers.add(o.getOfferer().getId())) {
                notifications.notify(o.getOfferer(),
                    NotificationType.ADMIN_CONTENT_REMOVED,
                    "Barter listing removed: \"" + title + "\"",
                    "An admin removed the listing your trade offer was attached to. Reason: "
                        + (reason == null || reason.isBlank() ? "No reason provided." : reason.trim()),
                    "/me/barter");
            }
        }
        // Delete offer photos + offer rows, then listing photos + listing.
        for (BarterOffer o : offerRepo.findByListing_IdOrderByCreatedAtDesc(l.getId())) {
            for (String fn : o.getPhotos()) storage.deleteBarterOfferPhoto(o.getId(), fn);
        }
        offerRepo.deleteByListing_Id(l.getId());
        for (String fn : l.getPhotos()) storage.deleteBarterListingPhoto(l.getId(), fn);
        barterRepo.delete(l);
        notifyContentRemoved(owner, "barter listing", title, reason);
        moderationLog.log(ModerationActionKind.DELETE_BARTER, id,
            "Barter listing '" + title + "'", admin, reason);
    }

    @Transactional
    public void deleteAuction(Long id, String reason, User admin) {
        Auction a = auctionRepo.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Auction not found."));
        User owner = a.getFinder();
        String title = a.getFoundReport().getTitle();
        // UC-19 post-cond: notify "relevant users" — every distinct bidder loses their bid when the auction dies.
        java.util.Set<Long> notifiedBidders = new java.util.HashSet<>();
        for (Bid b : bidRepo.findByAuction_IdOrderByPlacedAtDesc(a.getId())) {
            if (notifiedBidders.add(b.getBidder().getId())) {
                notifications.notify(b.getBidder(),
                    NotificationType.ADMIN_CONTENT_REMOVED,
                    "Auction removed: \"" + title + "\"",
                    "An admin removed an auction you bid on. Reason: "
                        + (reason == null || reason.isBlank() ? "No reason provided." : reason.trim()),
                    "/me/auctions");
            }
        }
        for (Bid b : bidRepo.findByAuction_IdOrderByPlacedAtDesc(a.getId())) bidRepo.delete(b);
        paymentRepo.findByAuction_Id(a.getId()).ifPresent(paymentRepo::delete);
        // Release the report so the finder can manage it again.
        a.getFoundReport().setStatus(ReportStatus.ACTIVE);
        auctionRepo.delete(a);
        notifyContentRemoved(owner, "auction", title, reason);
        moderationLog.log(ModerationActionKind.DELETE_AUCTION, id,
            "Auction '" + title + "'", admin, reason);
    }

    private void notifyContentRemoved(User owner, String kind, String title, String reason) {
        String msg = (reason == null || reason.isBlank()) ? null : reason.trim();
        // UC-19 step 11: spec wording — "Your post has been removed for violating guidelines".
        String body = "Your " + kind + " \"" + title + "\" has been removed for violating guidelines"
            + (msg == null ? "." : " — " + msg + ".");
        notifications.notify(owner, NotificationType.ADMIN_CONTENT_REMOVED,
            "Your post has been removed for violating guidelines",
            body, "/");
    }

    @Transactional(readOnly = true)
    public Page<BarterListing> listAllBarters(BarterListingStatus status, String q, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
            Sort.by(Sort.Direction.DESC, "createdAt"));
        Specification<BarterListing> spec = (root, cq, cb) -> {
            List<Predicate> preds = new ArrayList<>();
            if (status != null) preds.add(cb.equal(root.get("status"), status));
            if (q != null && !q.isBlank()) {
                String like = "%" + q.toLowerCase().trim() + "%";
                preds.add(cb.or(
                    cb.like(cb.lower(root.get("title")), like),
                    cb.like(cb.lower(root.get("description")), like)
                ));
            }
            return cb.and(preds.toArray(new Predicate[0]));
        };
        return barterRepo.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public Page<Auction> listAllAuctions(AuctionStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
            Sort.by(Sort.Direction.DESC, "startsAt"));
        if (status != null) {
            return auctionRepo.findByStatusOrderByEndsAtAsc(status, pageable);
        }
        return auctionRepo.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public PagedReports listAllReports(ReportType type, ItemCategory category, ReportStatus status,
                                       String q, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
            Sort.by(Sort.Direction.DESC, "createdAt"));
        Specification<LostFoundReport> spec = (root, cq, cb) -> {
            List<Predicate> preds = new java.util.ArrayList<>();
            // Unlike the public feed, admin sees every status by default.
            if (status != null) preds.add(cb.equal(root.get("status"), status));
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
        Page<ReportResponse> mapped = reportRepo.findAll(spec, pageable).map(ReportResponse::from);
        return PagedReports.from(mapped);
    }

    @Transactional(readOnly = true)
    public AnalyticsResponse analytics(Instant from, Instant to, String location, AccountStatus userStatus) {
        long totalUsers = userRepo.count();
        long blocked = userRepo.findAll().stream()
            .filter(u -> u.getAccountStatus() == AccountStatus.BLOCKED).count();
        long active = totalUsers - blocked;

        java.util.function.Predicate<Instant> inRange = (Instant t) -> {
            if (t == null) return false;
            if (from != null && t.isBefore(from)) return false;
            if (to != null && t.isAfter(to)) return false;
            return true;
        };
        // UC-21 alt step 4: optional case-insensitive location contains-filter.
        String locNeedle = (location == null || location.isBlank()) ? null : location.trim().toLowerCase();
        java.util.function.Predicate<LostFoundReport> matchesLocation = r -> locNeedle == null
            || (r.getLocation() != null && r.getLocation().toLowerCase().contains(locNeedle));
        // UC-21 alt step 4: optional user-status filter — only count reports/etc owned by users in that status.
        java.util.function.Predicate<LostFoundReport> matchesOwnerStatus = r -> userStatus == null
            || (r.getOwner() != null && r.getOwner().getAccountStatus() == userStatus);

        List<LostFoundReport> reports = reportRepo.findAll().stream()
            .filter(r -> inRange.test(r.getCreatedAt()))
            .filter(matchesLocation)
            .filter(matchesOwnerStatus)
            .toList();
        Map<String, Long> reportsByStatus = reports.stream()
            .collect(Collectors.groupingBy(r -> r.getStatus().name(), Collectors.counting()));
        Map<String, Long> reportsByType = reports.stream()
            .collect(Collectors.groupingBy(r -> r.getType().name(), Collectors.counting()));

        // UC-21: single-chart overview — splits active reports by Lost/Found type
        // and lumps every other status into its own bucket. Order matters for the chart.
        java.util.LinkedHashMap<String, Long> reportsOverview = new java.util.LinkedHashMap<>();
        reportsOverview.put("Lost", 0L);
        reportsOverview.put("Found", 0L);
        reportsOverview.put("Returned", 0L);
        reportsOverview.put("Expired", 0L);
        reportsOverview.put("Cancelled", 0L);
        for (LostFoundReport r : reports) {
            String key = switch (r.getStatus()) {
                case RETURNED -> "Returned";
                case EXPIRED -> "Expired";
                case CANCELLED -> "Cancelled";
                default -> r.getType().name().equals("LOST") ? "Lost" : "Found";
            };
            reportsOverview.merge(key, 1L, Long::sum);
        }
        Map<String, Long> reportsByCategory = reports.stream()
            .collect(Collectors.groupingBy(r -> r.getCategory().name(), Collectors.counting()));
        // Top 5 locations by frequency (case-insensitive grouping).
        Map<String, Long> topLocations = reports.stream()
            .map(r -> r.getLocation() == null ? "" : r.getLocation().trim())
            .filter(s -> !s.isEmpty())
            .collect(Collectors.groupingBy(String::toLowerCase, Collectors.counting()))
            .entrySet().stream()
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
            .limit(5)
            .collect(Collectors.toMap(
                e -> e.getKey().substring(0, 1).toUpperCase() + e.getKey().substring(1),
                Map.Entry::getValue,
                (a, b) -> a,
                java.util.LinkedHashMap::new
            ));

        // UC-21 stat #1: time-bucketed reports by type, ordered ascending.
        // Granularity follows the picked range so short windows (e.g. "Last 7 days")
        // produce daily points instead of one big month bucket; longer windows
        // (year / all-time / wide custom) stay monthly. Gaps are filled with 0s
        // so the line chart looks continuous across the picked range.
        Map<String, Map<String, Long>> reportsOverTime =
            buildReportsOverTime(reports, from, to);

        List<ClaimRequest> claims = claimRepo.findAll().stream()
            .filter(c -> inRange.test(c.getCreatedAt())).toList();
        Map<String, Long> claimsByStatus = claims.stream()
            .collect(Collectors.groupingBy(c -> c.getStatus().name(), Collectors.counting()));

        List<Auction> auctions = auctionRepo.findAll().stream()
            .filter(a -> inRange.test(a.getStartsAt())).toList();
        Map<String, Long> auctionsByStatus = auctions.stream()
            .collect(Collectors.groupingBy(a -> a.getStatus().name(), Collectors.counting()));

        BigDecimal revenue = paymentRepo.findAll().stream()
            .filter(p -> p.getStatus() == PaymentStatus.COMPLETED)
            .filter(p -> inRange.test(p.getCompletedAt()))
            .map(Payment::getAmountPkr)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<BarterListing> barters = barterRepo.findAll().stream()
            .filter(b -> inRange.test(b.getCreatedAt())).toList();
        Map<String, Long> bartersByStatus = barters.stream()
            .collect(Collectors.groupingBy(b -> b.getStatus().name(), Collectors.counting()));

        return new AnalyticsResponse(
            totalUsers, active, blocked,
            reports.size(), reportsByStatus, reportsByType, reportsByCategory, topLocations,
            reportsOverTime, reportsOverview,
            claims.size(), claimsByStatus,
            auctions.size(), auctionsByStatus, revenue,
            barters.size(), bartersByStatus
        );
    }

    /**
     * Build the time-series for the Lost-vs-Found chart with adaptive bucketing
     * (daily for ≤ 31-day windows, monthly otherwise) and gap-filled buckets so
     * the chart shows a continuous timeline across the picked range.
     */
    private Map<String, Map<String, Long>> buildReportsOverTime(
        List<LostFoundReport> reports, java.time.Instant from, java.time.Instant to
    ) {
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        java.time.LocalDate startDate;
        java.time.LocalDate endDate;
        if (from != null) {
            startDate = from.atZone(zone).toLocalDate();
        } else {
            startDate = reports.stream()
                .map(r -> r.getCreatedAt().atZone(zone).toLocalDate())
                .min(java.time.LocalDate::compareTo)
                .orElse(java.time.LocalDate.now(zone));
        }
        if (to != null) {
            endDate = to.atZone(zone).toLocalDate();
        } else {
            java.time.LocalDate latest = reports.stream()
                .map(r -> r.getCreatedAt().atZone(zone).toLocalDate())
                .max(java.time.LocalDate::compareTo)
                .orElse(java.time.LocalDate.now(zone));
            // Always extend to today so charts feel "live" rather than ending on the last data point.
            java.time.LocalDate today = java.time.LocalDate.now(zone);
            endDate = latest.isAfter(today) ? latest : today;
        }
        if (endDate.isBefore(startDate)) endDate = startDate;

        long span = java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate);
        boolean daily = span <= 31;
        java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern(
            daily ? "yyyy-MM-dd" : "yyyy-MM");

        // Pre-seed every bucket between start and end so the line chart has no gaps.
        java.util.LinkedHashMap<String, Map<String, Long>> out = new java.util.LinkedHashMap<>();
        java.time.LocalDate cursor = startDate;
        while (!cursor.isAfter(endDate)) {
            String key = cursor.format(fmt);
            out.computeIfAbsent(key, k -> {
                Map<String, Long> m = new java.util.HashMap<>();
                m.put("LOST", 0L);
                m.put("FOUND", 0L);
                return m;
            });
            cursor = daily ? cursor.plusDays(1) : cursor.plusMonths(1).withDayOfMonth(1);
        }
        // Bucket the actual reports.
        for (LostFoundReport r : reports) {
            java.time.LocalDate d = r.getCreatedAt().atZone(zone).toLocalDate();
            String key = (daily ? d : d.withDayOfMonth(1)).format(fmt);
            Map<String, Long> bucket = out.computeIfAbsent(key, k -> {
                Map<String, Long> m = new java.util.HashMap<>();
                m.put("LOST", 0L);
                m.put("FOUND", 0L);
                return m;
            });
            bucket.merge(r.getType().name(), 1L, Long::sum);
        }
        return out;
    }
}
