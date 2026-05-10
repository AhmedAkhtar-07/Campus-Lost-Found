package com.lostfound.auction;

import com.lostfound.auction.dto.AuctionDetailResponse;
import com.lostfound.auction.dto.AuctionSummary;
import com.lostfound.auction.dto.PaymentIntentResponse;
import com.lostfound.auction.dto.PlaceBidRequest;
import com.lostfound.auction.dto.StartAuctionRequest;
import com.lostfound.auth.User;
import com.lostfound.claim.ClaimRequestRepository;
import com.lostfound.claim.ClaimStatus;
import com.lostfound.common.ApiException;
import com.lostfound.lostfound.LostFoundReport;
import com.lostfound.lostfound.LostFoundReportRepository;
import com.lostfound.lostfound.ReportStatus;
import com.lostfound.lostfound.ReportType;
import com.lostfound.notification.NotificationService;
import com.lostfound.notification.NotificationType;
import com.stripe.model.PaymentIntent;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class AuctionService {

    public static final int AUCTION_ELIGIBILITY_DAYS = 10;
    // TEMP TESTING: posts become auction-eligible after 1 minute instead of 10 days.
    // Revert to AUCTION_ELIGIBILITY_DAYS-based check before submission.
    public static final java.time.Duration AUCTION_ELIGIBILITY_AGE = java.time.Duration.ofMinutes(1);
    /** UC-17: winner has this long to pay before forfeiture. */
    // TEMP TESTING: shortened to 1 minute so the team can quickly observe the
    // payment-expiry / forfeit path. Revert to ofHours(48) before submission.
    public static final java.time.Duration PAYMENT_WINDOW = java.time.Duration.ofMinutes(1);

    private final AuctionRepository auctionRepo;
    private final BidRepository bidRepo;
    private final PaymentRepository paymentRepo;
    private final LostFoundReportRepository reportRepo;
    private final ClaimRequestRepository claimRepo;
    private final StripeService stripe;
    private final NotificationService notifications;
    private final PaymentAuditService paymentAudit;

    public AuctionService(
        AuctionRepository auctionRepo,
        BidRepository bidRepo,
        PaymentRepository paymentRepo,
        LostFoundReportRepository reportRepo,
        ClaimRequestRepository claimRepo,
        StripeService stripe,
        NotificationService notifications,
        PaymentAuditService paymentAudit
    ) {
        this.auctionRepo = auctionRepo;
        this.bidRepo = bidRepo;
        this.paymentRepo = paymentRepo;
        this.reportRepo = reportRepo;
        this.claimRepo = claimRepo;
        this.stripe = stripe;
        this.notifications = notifications;
        this.paymentAudit = paymentAudit;
    }

    // ========== UC-15: Start Auction ==========

    @Transactional
    public AuctionDetailResponse startAuction(Long reportId, StartAuctionRequest req, User finder) {
        LostFoundReport r = reportRepo.findById(reportId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Report not found."));

        if (!r.getOwner().getId().equals(finder.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the finder can auction this item.");
        }
        if (r.getType() != ReportType.FOUND) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only FOUND reports can be auctioned.");
        }
        if (r.getStatus() != ReportStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Only ACTIVE reports can be auctioned (current: " + r.getStatus() + ").");
        }
        Duration age = Duration.between(r.getCreatedAt(), Instant.now());
        if (age.compareTo(AUCTION_ELIGIBILITY_AGE) < 0) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Reports become eligible for auction after "
                    + AUCTION_ELIGIBILITY_AGE.toSeconds() + " seconds (this one: "
                    + age.toSeconds() + ").");
        }
        if (!claimRepo.findByFoundReport_IdAndStatus(r.getId(), ClaimStatus.ACCEPTED).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT,
                "This report has an accepted claim and cannot be auctioned.");
        }
        Instant now = Instant.now();
        Auction a = auctionRepo.findByFoundReport_Id(r.getId()).orElse(null);
        if (a != null) {
            // Relisting is allowed when the prior auction received no bids — either it was
            // cancelled by the finder (no-bid state) or it expired to ENDED with nobody winning.
            // The DB has a unique constraint on found_report_id, so we reuse the same row.
            boolean priorHadNoBids = bidRepo.findByAuction_IdOrderByPlacedAtDesc(a.getId()).isEmpty();
            boolean relistable = priorHadNoBids
                && (a.getStatus() == AuctionStatus.CANCELLED || a.getStatus() == AuctionStatus.ENDED);
            if (!relistable) {
                throw new ApiException(HttpStatus.CONFLICT, "This report already has an auction.");
            }
            a.setCurrentBid(null);
            a.setCurrentBidder(null);
            a.setFinalPrice(null);
            a.setWinner(null);
            a.setPaymentDeadline(null);
            a.setFinderConfirmedAt(null);
            a.setWinnerConfirmedAt(null);
        } else {
            a = new Auction();
            a.setFoundReport(r);
            a.setFinder(finder);
            a.setStartsAt(now);
        }
        a.setStartingPrice(req.startingPrice());
        a.setMinimumBidIncrement(req.minimumBidIncrement());
        // TEMP TESTING: auctions end after 5 minutes regardless of requested durationDays.
        // Revert to: a.setEndsAt(now.plus(Duration.ofDays(req.durationDays()))); before submission.
        a.setEndsAt(now.plus(Duration.ofMinutes(5)));
        a.setStatus(AuctionStatus.LIVE);
        Auction saved = auctionRepo.save(a);

        r.setStatus(ReportStatus.IN_AUCTION);

        // UC-15 step 10: confirm to the finder that the auction is live in the feed.
        notifications.notify(
            finder,
            NotificationType.AUCTION_PUBLISHED,
            "Your auction is live: \"" + r.getTitle() + "\"",
            "Starts at PKR " + saved.getStartingPrice() + ". Bidders can place offers now.",
            "/auctions/" + saved.getId()
        );

        return AuctionDetailResponse.from(saved, List.of(), null,
            finder == null ? null : finder.getId());
    }

    // ========== UC-16: Browse + place bid ==========

    @Transactional
    public Page<AuctionSummary> browse(int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        // UC-16 step 2: show Live + every "ended" state (ENDED awaiting payment,
        // PAID awaiting handover, fully COMPLETED). Only CANCELLED is hidden so
        // the auction tab keeps a record of finished auctions instead of having
        // them disappear when they transition past ENDED.
        Specification<Auction> spec = (root, cq, cb) -> {
            // Sort LIVE first, then everything else; within each, by endsAt ascending.
            jakarta.persistence.criteria.Expression<Object> statusOrder = cb.selectCase()
                .when(cb.equal(root.get("status"), AuctionStatus.LIVE), 0)
                .otherwise(1);
            cq.orderBy(cb.asc(statusOrder), cb.desc(root.get("endsAt")));
            // UC-20: hide auctions whose finder has been blocked.
            jakarta.persistence.criteria.Predicate notBlocked = cb.equal(
                root.get("finder").get("accountStatus"), com.lostfound.auth.AccountStatus.ACTIVE);
            jakarta.persistence.criteria.Predicate visibleStatus = root.get("status").in(
                AuctionStatus.LIVE,
                AuctionStatus.ENDED,
                AuctionStatus.PAID,
                AuctionStatus.COMPLETED
            );
            return cb.and(notBlocked, visibleStatus);
        };
        Page<Auction> page1 = auctionRepo.findAll(spec, pageable);
        Instant now = Instant.now();
        for (Auction a : page1.getContent()) {
            if (a.getStatus() == AuctionStatus.LIVE && a.getEndsAt().isBefore(now)) endAuction(a);
            if (a.getStatus() == AuctionStatus.ENDED) forfeitIfPaymentExpired(a);
        }
        return page1.map(AuctionSummary::from);
    }

    @Transactional(readOnly = true)
    public List<AuctionSummary> mine(User user) {
        List<AuctionSummary> mine = new ArrayList<>();
        for (Auction a : auctionRepo.findByFinder_IdOrderByStartsAtDesc(user.getId())) {
            mine.add(AuctionSummary.from(a));
        }
        // Auctions where user has bid (collect distinct auctions)
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (Bid b : bidRepo.findByBidder_IdOrderByPlacedAtDesc(user.getId())) {
            if (seen.add(b.getAuction().getId())
                && !b.getAuction().getFinder().getId().equals(user.getId())) {
                mine.add(AuctionSummary.from(b.getAuction()));
            }
        }
        return mine;
    }

    @Transactional
    public AuctionDetailResponse get(Long id, User viewer) {
        Auction a = auctionRepo.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Auction not found."));
        if (a.getStatus() == AuctionStatus.LIVE && a.getEndsAt().isBefore(Instant.now())) {
            endAuction(a);
        }
        if (a.getStatus() == AuctionStatus.ENDED) {
            forfeitIfPaymentExpired(a);
        }
        List<Bid> bids = bidRepo.findByAuction_IdOrderByPlacedAtDesc(a.getId());
        Payment payment = paymentRepo.findByAuction_Id(a.getId()).orElse(null);
        return AuctionDetailResponse.from(a, bids, payment, viewer == null ? null : viewer.getId());
    }

    @Transactional
    public AuctionDetailResponse placeBid(Long id, PlaceBidRequest req, User bidder) {
        Auction a = auctionRepo.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Auction not found."));
        if (a.getStatus() == AuctionStatus.LIVE && a.getEndsAt().isBefore(Instant.now())) {
            endAuction(a);
        }
        if (a.getStatus() != AuctionStatus.LIVE) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Auction is not accepting bids (status: " + a.getStatus() + ").");
        }
        if (a.getFinder().getId().equals(bidder.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot bid on your own auction.");
        }

        BigDecimal amount = req.amount();
        if (a.getCurrentBid() == null) {
            // First bid: either match the starting price exactly, or jump by at least one
            // full increment above it. Anything in between would skip the increment rule
            // and leave the auction on weird non-increment numbers (e.g., 2100 with start=2000,
            // increment=500 would force the next bid to 2600 instead of the expected 2500).
            BigDecimal start = a.getStartingPrice();
            BigDecimal minFirstAbove = start.add(a.getMinimumBidIncrement());
            boolean equalsStart = amount.compareTo(start) == 0;
            boolean atOrAboveJump = amount.compareTo(minFirstAbove) >= 0;
            if (!equalsStart && !atOrAboveJump) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                    "First bid must be exactly PKR " + start
                        + " (the starting price) or at least PKR " + minFirstAbove
                        + " (starting + minimum increment).");
            }
        } else {
            BigDecimal minNext = a.getCurrentBid().add(a.getMinimumBidIncrement());
            if (amount.compareTo(minNext) < 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Your bid must be at least PKR " + minNext
                        + " (current PKR " + a.getCurrentBid()
                        + " + minimum increment PKR " + a.getMinimumBidIncrement() + ").");
            }
        }

        // Notify previous high bidder they were outbid (before overwriting)
        User prev = a.getCurrentBidder();
        BigDecimal prevAmt = a.getCurrentBid();

        Bid b = new Bid();
        b.setAuction(a);
        b.setBidder(bidder);
        b.setAmount(amount);
        bidRepo.save(b);

        a.setCurrentBid(amount);
        a.setCurrentBidder(bidder);

        // UC-16 step 10: notify *previous bidders* (plural) — every distinct prior bidder
        // on this auction except the new bidder, so anyone who has ever participated learns
        // there's a new high. Includes the immediate previous high bidder.
        java.util.Set<Long> notifiedBidders = new java.util.HashSet<>();
        for (Bid past : bidRepo.findByAuction_IdOrderByPlacedAtDesc(a.getId())) {
            User pb = past.getBidder();
            if (pb.getId().equals(bidder.getId())) continue;
            if (!notifiedBidders.add(pb.getId())) continue;
            boolean wasImmediatePrev = prev != null && pb.getId().equals(prev.getId());
            notifications.notify(
                pb,
                NotificationType.AUCTION_OUTBID,
                wasImmediatePrev
                    ? "Outbid on \"" + a.getFoundReport().getTitle() + "\" — new high PKR " + amount
                    : "New high bid on \"" + a.getFoundReport().getTitle() + "\" — PKR " + amount,
                wasImmediatePrev
                    ? "Was PKR " + prevAmt + ". Bid again if you still want it."
                    : "An auction you bid on has a new highest bid. Bid again if you still want it.",
                "/auctions/" + a.getId()
            );
        }

        // UC-16 step 10: notify auction owner of new highest bid
        notifications.notify(
            a.getFinder(),
            NotificationType.AUCTION_NEW_BID,
            "New high bid on \"" + a.getFoundReport().getTitle() + "\"",
            bidder.getName() + " bid PKR " + amount + ".",
            "/auctions/" + a.getId()
        );

        return get(a.getId(), bidder);
    }

    /** Internal: transition LIVE → ENDED, declare winner. Idempotent. */
    void endAuction(Auction a) {
        if (a.getStatus() != AuctionStatus.LIVE) return;
        a.setStatus(AuctionStatus.ENDED);
        a.setFinalPrice(a.getCurrentBid());
        a.setWinner(a.getCurrentBidder());

        if (a.getWinner() != null) {
            a.setPaymentDeadline(Instant.now().plus(PAYMENT_WINDOW));
            notifications.notify(
                a.getWinner(),
                NotificationType.AUCTION_WON,
                "You won the auction for \"" + a.getFoundReport().getTitle() + "\"",
                "Pay PKR " + a.getFinalPrice() + " within 1 minute to claim it.",
                "/auctions/" + a.getId()
            );
            notifications.notify(
                a.getFinder(),
                NotificationType.AUCTION_ENDED_FINDER,
                "Your auction ended: \"" + a.getFoundReport().getTitle() + "\"",
                a.getWinner().getName() + " won at PKR " + a.getFinalPrice() + ". Awaiting their payment.",
                "/auctions/" + a.getId()
            );
        } else {
            // No bids → report returns to ACTIVE so the finder can relist without having to cancel first.
            a.getFoundReport().setStatus(ReportStatus.ACTIVE);
            notifications.notify(
                a.getFinder(),
                NotificationType.AUCTION_NO_BIDS,
                "Your auction ended with no bids: \"" + a.getFoundReport().getTitle() + "\"",
                "You can relist or cancel.",
                "/auctions/" + a.getId()
            );
        }
    }

    /**
     * UC-17 alt: payment window expired without successful payment.
     * Forfeit current winner, declare next-highest bidder as new winner.
     * If no more bidders → auction stays ENDED with no winner; finder can cancel.
     * Idempotent (safe to call repeatedly on read).
     */
    void forfeitIfPaymentExpired(Auction a) {
        if (a.getStatus() != AuctionStatus.ENDED) return;
        if (a.getPaymentDeadline() == null || a.getPaymentDeadline().isAfter(Instant.now())) return;
        // Already paid? skip
        if (paymentRepo.findByAuction_Id(a.getId())
                .filter(p -> p.getStatus() == PaymentStatus.COMPLETED).isPresent()) return;

        User forfeited = a.getWinner();
        notifications.notify(
            forfeited,
            NotificationType.AUCTION_FORFEITED,
            "Your win on \"" + a.getFoundReport().getTitle() + "\" was forfeited",
            "Payment window of 1 minute expired without payment.",
            "/auctions/" + a.getId()
        );

        // Find next-highest bidder (excluding the forfeited one)
        List<Bid> bids = bidRepo.findByAuction_IdOrderByPlacedAtDesc(a.getId());
        // Sort by amount desc, then placedAt asc
        bids.sort((x, y) -> {
            int c = y.getAmount().compareTo(x.getAmount());
            return c != 0 ? c : x.getPlacedAt().compareTo(y.getPlacedAt());
        });
        Bid next = bids.stream()
            .filter(b -> !b.getBidder().getId().equals(forfeited.getId()))
            .findFirst().orElse(null);

        if (next != null) {
            a.setWinner(next.getBidder());
            a.setFinalPrice(next.getAmount());
            a.setCurrentBid(next.getAmount());
            a.setCurrentBidder(next.getBidder());
            a.setPaymentDeadline(Instant.now().plus(PAYMENT_WINDOW));
            // Clear any pending Payment for the forfeited winner
            paymentRepo.findByAuction_Id(a.getId())
                .filter(p -> p.getStatus() != PaymentStatus.COMPLETED)
                .ifPresent(p -> {
                    paymentAudit.record(p, p.getStatus(), PaymentStatus.FAILED, "forfeit_window_expired");
                    paymentRepo.delete(p);
                });
            notifications.notify(
                next.getBidder(),
                NotificationType.AUCTION_WON,
                "You won the auction for \"" + a.getFoundReport().getTitle() + "\"",
                "The previous winner forfeited. Pay PKR " + next.getAmount() + " within 1 minute to claim it.",
                "/auctions/" + a.getId()
            );
            notifications.notify(
                a.getFinder(),
                NotificationType.AUCTION_ENDED_FINDER,
                "Auction reassigned: \"" + a.getFoundReport().getTitle() + "\"",
                next.getBidder().getName() + " is the new winner at PKR " + next.getAmount() + ".",
                "/auctions/" + a.getId()
            );
        } else {
            // No more bidders left
            a.setWinner(null);
            a.setFinalPrice(null);
            a.setPaymentDeadline(null);
            paymentRepo.findByAuction_Id(a.getId())
                .filter(p -> p.getStatus() != PaymentStatus.COMPLETED)
                .ifPresent(p -> {
                    paymentAudit.record(p, p.getStatus(), PaymentStatus.FAILED, "forfeit_no_remaining_bidders");
                    paymentRepo.delete(p);
                });
            notifications.notify(
                a.getFinder(),
                NotificationType.AUCTION_NO_BIDS,
                "Auction has no remaining bidders: \"" + a.getFoundReport().getTitle() + "\"",
                "All bidders forfeited. You can cancel the auction or relist later.",
                "/auctions/" + a.getId()
            );
        }
    }

    // ========== UC-17: Payment ==========

    @Transactional
    public PaymentIntentResponse createPaymentIntent(Long auctionId, User payer) {
        Auction a = auctionRepo.findById(auctionId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Auction not found."));
        // Auto-forfeit if window expired before payment
        if (a.getStatus() == AuctionStatus.ENDED) forfeitIfPaymentExpired(a);
        if (a.getStatus() != AuctionStatus.ENDED) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Payment is only available after the auction ends (current: " + a.getStatus() + ").");
        }
        if (a.getWinner() == null || !a.getWinner().getId().equals(payer.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the winner can pay for this auction.");
        }
        if (a.getPaymentDeadline() != null && a.getPaymentDeadline().isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.CONFLICT, "Payment window has expired.");
        }
        if (paymentRepo.findByAuction_Id(a.getId()).filter(p -> p.getStatus() == PaymentStatus.COMPLETED).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Payment is already completed.");
        }

        BigDecimal pkr = a.getFinalPrice();
        BigDecimal usd = stripe.convertPkrToUsd(pkr);
        PaymentIntent pi = stripe.createPaymentIntent(usd, a.getId(), payer.getId());

        // Upsert Payment row in PENDING state
        Payment p = paymentRepo.findByAuction_Id(a.getId()).orElseGet(Payment::new);
        PaymentStatus prev = p.getId() == null ? null : p.getStatus();
        p.setAuction(a);
        p.setPayer(payer);
        p.setAmountPkr(pkr);
        p.setAmountUsd(usd);
        p.setMethod(PaymentMethod.CARD);
        p.setStatus(PaymentStatus.PENDING);
        p.setStripePaymentIntentId(pi.getId());
        if (p.getTransactionRef() == null) {
            p.setTransactionRef("LF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        }
        paymentRepo.save(p);
        // NFR-11: persistent audit row — record the transition into PENDING.
        paymentAudit.record(p, prev, PaymentStatus.PENDING, "intent_created");

        return new PaymentIntentResponse(
            pi.getClientSecret(),
            pi.getId(),
            usd,
            pkr,
            stripe.getPublishableKey()
        );
    }

    /** Frontend confirms after Stripe.js succeeds; we re-verify directly with Stripe. */
    @Transactional
    public AuctionDetailResponse confirmPayment(Long auctionId, User payer) {
        Auction a = auctionRepo.findById(auctionId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Auction not found."));
        if (a.getWinner() == null || !a.getWinner().getId().equals(payer.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the winner can confirm this payment.");
        }
        Payment p = paymentRepo.findByAuction_Id(a.getId())
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No payment to confirm."));

        // Idempotent: if already completed, just return the current state — don't re-run side effects.
        if (p.getStatus() == PaymentStatus.COMPLETED) {
            return get(a.getId(), payer);
        }

        PaymentIntent pi = stripe.retrievePaymentIntent(p.getStripePaymentIntentId());
        if (!"succeeded".equals(pi.getStatus())) {
            PaymentStatus prevFail = p.getStatus();
            p.setStatus(PaymentStatus.FAILED);
            paymentAudit.record(p, prevFail, PaymentStatus.FAILED, "stripe_status_" + pi.getStatus());
            // N7: tell the winner so the bell shows a record + retry link, not just a transient
            // toast. Helps if they close the tab between the failed attempt and the deadline.
            notifications.notify(
                payer,
                NotificationType.AUCTION_PAYMENT_FAILED,
                "Payment failed for \"" + a.getFoundReport().getTitle() + "\"",
                "Stripe declined the payment (status: " + pi.getStatus() + "). Retry before the payment window expires.",
                "/auctions/" + a.getId()
            );
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED,
                "Stripe says the payment is not succeeded (status: " + pi.getStatus() + ").");
        }
        PaymentStatus prevOk = p.getStatus();
        p.setStatus(PaymentStatus.COMPLETED);
        p.setStripeChargeId(stripe.chargeIdOf(pi));
        p.setCompletedAt(Instant.now());
        paymentAudit.record(p, prevOk, PaymentStatus.COMPLETED, "stripe_succeeded");

        a.setStatus(AuctionStatus.PAID);

        notifications.notify(
            a.getFinder(),
            NotificationType.AUCTION_PAID,
            "Winner paid for \"" + a.getFoundReport().getTitle() + "\"",
            "PKR " + a.getFinalPrice() + " received. Arrange the handover and confirm completion.",
            "/auctions/" + a.getId()
        );
        notifications.notify(
            payer,
            NotificationType.AUCTION_PAYMENT_CONFIRMED,
            "Payment confirmed for \"" + a.getFoundReport().getTitle() + "\"",
            "PKR " + a.getFinalPrice() + " was charged successfully. Coordinate handover with the finder.",
            "/auctions/" + a.getId()
        );

        return get(a.getId(), payer);
    }

    // ========== UC-18: Confirm completion ==========

    @Transactional
    public AuctionDetailResponse confirmCompletion(Long auctionId, User user) {
        Auction a = auctionRepo.findById(auctionId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Auction not found."));
        boolean isFinder = a.getFinder().getId().equals(user.getId());
        boolean isWinner = a.getWinner() != null && a.getWinner().getId().equals(user.getId());
        if (!isFinder && !isWinner) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the finder or winner can confirm.");
        }
        if (a.getStatus() != AuctionStatus.PAID && a.getStatus() != AuctionStatus.COMPLETED) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Confirmation is only available after payment (current: " + a.getStatus() + ").");
        }
        if (a.getStatus() == AuctionStatus.COMPLETED) return get(a.getId(), user);

        Instant now = Instant.now();
        if (isFinder && a.getFinderConfirmedAt() == null) a.setFinderConfirmedAt(now);
        if (isWinner && a.getWinnerConfirmedAt() == null) a.setWinnerConfirmedAt(now);

        if (a.getFinderConfirmedAt() != null && a.getWinnerConfirmedAt() != null) {
            a.setStatus(AuctionStatus.COMPLETED);
            a.getFoundReport().setStatus(ReportStatus.RETURNED);
            // N6: notify BOTH parties so the second confirmer (actor) also gets the record.
            User other = isFinder ? a.getWinner() : a.getFinder();
            notifications.notify(
                other,
                NotificationType.AUCTION_COMPLETED,
                "Auction completed: \"" + a.getFoundReport().getTitle() + "\"",
                "Both parties confirmed the handover.",
                "/auctions/" + a.getId()
            );
            notifications.notify(
                user,
                NotificationType.AUCTION_COMPLETED,
                "Auction completed: \"" + a.getFoundReport().getTitle() + "\"",
                "You and " + other.getName() + " both confirmed — the handover is done.",
                "/auctions/" + a.getId()
            );
        }

        return get(a.getId(), user);
    }

    @Transactional
    public void cancel(Long auctionId, User finder) {
        Auction a = auctionRepo.findById(auctionId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Auction not found."));
        if (!a.getFinder().getId().equals(finder.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the finder can cancel.");
        }
        if (a.getStatus() != AuctionStatus.LIVE && a.getStatus() != AuctionStatus.ENDED) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Cannot cancel an auction in status " + a.getStatus());
        }
        if (!bidRepo.findByAuction_IdOrderByPlacedAtDesc(a.getId()).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Cannot cancel — bids have already been placed. Let the auction run its course.");
        }
        a.setStatus(AuctionStatus.CANCELLED);
        a.getFoundReport().setStatus(ReportStatus.ACTIVE); // back to ACTIVE so finder can manage normally
    }
}
