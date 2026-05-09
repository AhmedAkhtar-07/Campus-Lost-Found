package com.lostfound.activity;

import com.lostfound.activity.dto.ActivityItem;
import com.lostfound.auction.Auction;
import com.lostfound.auction.AuctionRepository;
import com.lostfound.auction.AuctionStatus;
import com.lostfound.auction.Bid;
import com.lostfound.auction.BidRepository;
import com.lostfound.auth.User;
import com.lostfound.barter.BarterOffer;
import com.lostfound.barter.BarterOfferRepository;
import com.lostfound.barter.BarterOfferStatus;
import com.lostfound.claim.ClaimRequest;
import com.lostfound.claim.ClaimRequestRepository;
import com.lostfound.claim.ClaimStatus;
import com.lostfound.lostfound.LostFoundReport;
import com.lostfound.lostfound.LostFoundReportRepository;
import com.lostfound.lostfound.ReportStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class ActivityService {

    private final LostFoundReportRepository reportRepo;
    private final ClaimRequestRepository claimRepo;
    private final BarterOfferRepository offerRepo;
    private final AuctionRepository auctionRepo;
    private final BidRepository bidRepo;

    public ActivityService(
        LostFoundReportRepository reportRepo,
        ClaimRequestRepository claimRepo,
        BarterOfferRepository offerRepo,
        AuctionRepository auctionRepo,
        BidRepository bidRepo
    ) {
        this.reportRepo = reportRepo;
        this.claimRepo = claimRepo;
        this.offerRepo = offerRepo;
        this.auctionRepo = auctionRepo;
        this.bidRepo = bidRepo;
    }

    @Transactional(readOnly = true)
    public List<ActivityItem> feed(User user) {
        List<ActivityItem> items = new ArrayList<>();

        // --- Reports owned by user ---
        List<LostFoundReport> myReports = reportRepo.findByOwner_IdOrderByCreatedAtDesc(user.getId());
        for (LostFoundReport r : myReports) {
            String type = r.getType().name(); // LOST or FOUND
            items.add(new ActivityItem(
                ActivityKind.REPORT_POSTED,
                r.getCreatedAt(),
                "You posted a " + r.getType().name().toLowerCase() + " report",
                r.getTitle(),
                "/reports/" + r.getId(),
                type,
                null
            ));
            boolean terminal = r.getStatus() == ReportStatus.RETURNED
                || r.getStatus() == ReportStatus.CANCELLED
                || r.getStatus() == ReportStatus.EXPIRED;
            if (terminal && r.getUpdatedAt() != null && r.getUpdatedAt().isAfter(r.getCreatedAt())) {
                items.add(new ActivityItem(
                    ActivityKind.REPORT_RESOLVED,
                    r.getUpdatedAt(),
                    resolutionTitle(r),
                    r.getTitle(),
                    "/reports/" + r.getId(),
                    type,
                    null
                ));
            }
        }

        // --- Claims submitted by user ---
        for (ClaimRequest c : claimRepo.findByClaimant_IdOrderByCreatedAtDesc(user.getId())) {
            items.add(new ActivityItem(
                ActivityKind.CLAIM_SUBMITTED,
                c.getCreatedAt(),
                "You claimed \"" + c.getFoundReport().getTitle() + "\"",
                "Awaiting the finder's decision.",
                "/claims/" + c.getId()
            ));
            if (c.getStatus() != ClaimStatus.PENDING && c.getRespondedAt() != null) {
                items.add(new ActivityItem(
                    ActivityKind.CLAIM_ANSWERED,
                    c.getRespondedAt(),
                    "Your claim was " + c.getStatus().name().toLowerCase(),
                    c.getFoundReport().getTitle(),
                    "/claims/" + c.getId()
                ));
            }
        }

        // --- Claims received on user's FOUND reports ---
        for (ClaimRequest c : claimRepo.findByFoundReport_Owner_IdOrderByCreatedAtDesc(user.getId())) {
            items.add(new ActivityItem(
                ActivityKind.CLAIM_RECEIVED,
                c.getCreatedAt(),
                c.getClaimant().getName() + " claimed \"" + c.getFoundReport().getTitle() + "\"",
                "Review the verification answers.",
                "/reports/" + c.getFoundReport().getId()
            ));
            if (c.getStatus() != ClaimStatus.PENDING && c.getRespondedAt() != null) {
                items.add(new ActivityItem(
                    ActivityKind.CLAIM_RESPONDED,
                    c.getRespondedAt(),
                    "You " + c.getStatus().name().toLowerCase()
                        + " " + c.getClaimant().getName() + "'s claim",
                    c.getFoundReport().getTitle(),
                    "/reports/" + c.getFoundReport().getId()
                ));
            }
        }

        // --- Barter offers submitted by user ---
        for (BarterOffer o : offerRepo.findByOfferer_IdOrderByCreatedAtDesc(user.getId())) {
            items.add(new ActivityItem(
                ActivityKind.OFFER_SUBMITTED,
                o.getCreatedAt(),
                "You offered \"" + o.getOfferTitle() + "\" for \"" + o.getListing().getTitle() + "\"",
                "Awaiting the listing owner's decision.",
                "/barter/" + o.getListing().getId()
            ));
            if (o.getStatus() != BarterOfferStatus.PENDING && o.getRespondedAt() != null) {
                items.add(new ActivityItem(
                    ActivityKind.OFFER_ANSWERED,
                    o.getRespondedAt(),
                    "Your offer was " + o.getStatus().name().toLowerCase(),
                    o.getListing().getTitle(),
                    "/barter/" + o.getListing().getId()
                ));
            }
        }

        // --- Barter offers received on user's listings ---
        for (BarterOffer o : offerRepo.findByListing_Owner_IdOrderByCreatedAtDesc(user.getId())) {
            items.add(new ActivityItem(
                ActivityKind.OFFER_RECEIVED,
                o.getCreatedAt(),
                o.getOfferer().getName() + " offered \"" + o.getOfferTitle() + "\"",
                "For your listing \"" + o.getListing().getTitle() + "\".",
                "/barter/" + o.getListing().getId()
            ));
            if (o.getStatus() != BarterOfferStatus.PENDING && o.getRespondedAt() != null) {
                items.add(new ActivityItem(
                    ActivityKind.OFFER_RESPONDED,
                    o.getRespondedAt(),
                    "You " + o.getStatus().name().toLowerCase()
                        + " " + o.getOfferer().getName() + "'s offer",
                    o.getListing().getTitle(),
                    "/barter/" + o.getListing().getId()
                ));
            }
        }

        // --- Auctions started by user ---
        for (Auction a : auctionRepo.findByFinder_IdOrderByStartsAtDesc(user.getId())) {
            items.add(new ActivityItem(
                ActivityKind.AUCTION_STARTED,
                a.getStartsAt(),
                "You started an auction for \"" + a.getFoundReport().getTitle() + "\"",
                "Starting price PKR " + a.getStartingPrice(),
                "/auctions/" + a.getId()
            ));
        }

        // --- Bids placed by user (UC-23: split into Active / Won / Lost) ---
        for (Bid b : bidRepo.findByBidder_IdOrderByPlacedAtDesc(user.getId())) {
            Auction a = b.getAuction();
            String outcome;
            if (a.getStatus() == AuctionStatus.LIVE) {
                outcome = "ACTIVE";
            } else {
                // Once the auction has ended/paid/completed, the highest-bid bidder is the winner.
                Long winnerId = a.getWinner() == null ? null : a.getWinner().getId();
                outcome = (winnerId != null && winnerId.equals(user.getId())) ? "WON" : "LOST";
            }
            items.add(new ActivityItem(
                ActivityKind.AUCTION_BID_PLACED,
                b.getPlacedAt(),
                "You bid PKR " + b.getAmount() + " on \"" + a.getFoundReport().getTitle() + "\"",
                null,
                "/auctions/" + a.getId(),
                null,
                outcome
            ));
        }

        items.sort(Comparator.comparing(ActivityItem::timestamp).reversed());
        return items;
    }

    private String resolutionTitle(LostFoundReport r) {
        return switch (r.getStatus()) {
            case RETURNED -> r.getType().name().equals("FOUND")
                ? "You marked \"" + r.getTitle() + "\" as handed over"
                : "You marked \"" + r.getTitle() + "\" as recovered";
            case CANCELLED -> "You cancelled \"" + r.getTitle() + "\"";
            case EXPIRED -> "\"" + r.getTitle() + "\" expired";
            default -> r.getTitle();
        };
    }
}
