package com.lostfound.admin;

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
        StorageService storage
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
        // Pre-fetch all report owners in one query to avoid N+1 (counts per user).
        Page<User> users = userRepo.findAll(spec, pageable);
        Map<Long, Long> reportCounts = new HashMap<>();
        for (User u : users.getContent()) {
            reportCounts.put(u.getId(),
                (long) reportRepo.findByOwner_IdOrderByCreatedAtDesc(u.getId()).size());
        }
        return users.map(u -> AdminUserResponse.from(u, reportCounts.getOrDefault(u.getId(), 0L)));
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
        u.setAccountStatus(newStatus);
        if (newStatus == AccountStatus.BLOCKED) {
            String msg = (reason == null || reason.isBlank()) ? "No reason provided." : reason.trim();
            notifications.notify(u, NotificationType.ADMIN_ACCOUNT_BLOCKED,
                "Your account has been blocked",
                "An admin has blocked your account. Reason: " + msg, "/");
        } else {
            notifications.notify(u, NotificationType.ADMIN_ACCOUNT_UNBLOCKED,
                "Your account has been restored",
                "An admin has unblocked your account. You can sign in and post again.", "/");
        }
        return AdminUserResponse.from(u,
            reportRepo.findByOwner_IdOrderByCreatedAtDesc(u.getId()).size());
    }

    @Transactional
    public void deleteReport(Long id, String reason) {
        LostFoundReport r = reportRepo.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Report not found."));
        User owner = r.getOwner();
        String title = r.getTitle();
        // Cancel any auction on this report first to clear the FK.
        auctionRepo.findByFoundReport_Id(id).ifPresent(a -> {
            bidRepo.findByAuction_IdOrderByPlacedAtDesc(a.getId()).forEach(bidRepo::delete);
            paymentRepo.findByAuction_Id(a.getId()).ifPresent(paymentRepo::delete);
            auctionRepo.delete(a);
        });
        claimRepo.deleteByFoundReport_Id(id);
        for (String fn : r.getPhotos()) storage.deleteReportPhoto(id, fn);
        reportRepo.delete(r);
        notifyContentRemoved(owner, "report", title, reason);
    }

    @Transactional
    public void deleteBarter(Long id, String reason) {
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
    }

    @Transactional
    public void deleteAuction(Long id, String reason) {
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
    }

    private void notifyContentRemoved(User owner, String kind, String title, String reason) {
        String msg = (reason == null || reason.isBlank()) ? "No reason provided." : reason.trim();
        notifications.notify(owner, NotificationType.ADMIN_CONTENT_REMOVED,
            "Your " + kind + " was removed by an admin",
            "\"" + title + "\" — reason: " + msg, "/");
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
    public AnalyticsResponse analytics(Instant from, Instant to) {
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

        List<LostFoundReport> reports = reportRepo.findAll().stream()
            .filter(r -> inRange.test(r.getCreatedAt())).toList();
        Map<String, Long> reportsByStatus = reports.stream()
            .collect(Collectors.groupingBy(r -> r.getStatus().name(), Collectors.counting()));
        Map<String, Long> reportsByType = reports.stream()
            .collect(Collectors.groupingBy(r -> r.getType().name(), Collectors.counting()));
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
            claims.size(), claimsByStatus,
            auctions.size(), auctionsByStatus, revenue,
            barters.size(), bartersByStatus
        );
    }
}
