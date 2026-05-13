package com.lostfound.auction.dto;

import com.lostfound.auction.Auction;
import com.lostfound.auction.AuctionStatus;
import com.lostfound.auction.Bid;
import com.lostfound.auction.Payment;
import com.lostfound.auction.PaymentMethod;
import com.lostfound.auction.PaymentStatus;
import com.lostfound.lostfound.ContactPreference;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record AuctionDetailResponse(
    Long id,
    Long reportId,
    String reportTitle,
    String reportDescription,
    List<String> reportPhotoUrls,
    String finderName,
    Long finderId,
    BigDecimal startingPrice,
    BigDecimal minimumBidIncrement,
    BigDecimal currentBid,
    String currentBidderName,
    Long currentBidderId,
    BigDecimal finalPrice,
    String winnerName,
    Long winnerId,
    Instant startsAt,
    Instant endsAt,
    AuctionStatus status,
    boolean isFinder,
    boolean isCurrentHighBidder,
    boolean isWinner,
    Instant paymentDeadline,
    Instant finderConfirmedAt,
    Instant winnerConfirmedAt,
    List<BidEntry> bids,
    PaymentSnapshot payment,
    /** Populated when status >= ENDED and viewer is finder or winner. */
    ContactExchange contacts
) {
    public record ContactExchange(
        String finderEmail,
        String finderPhone,
        String winnerEmail
    ) {}

    public record BidEntry(String bidderName, BigDecimal amount, Instant placedAt) {
        public static BidEntry from(Bid b) {
            return new BidEntry(b.getBidder().getName(), b.getAmount(), b.getPlacedAt());
        }
    }

    public record PaymentSnapshot(
        Long id,
        BigDecimal amountPkr,
        BigDecimal amountUsd,
        PaymentMethod method,
        PaymentStatus status,
        String transactionRef,
        String stripePaymentIntentId,
        Instant createdAt,
        Instant completedAt
    ) {
        public static PaymentSnapshot from(Payment p) {
            return new PaymentSnapshot(
                p.getId(), p.getAmountPkr(), p.getAmountUsd(), p.getMethod(),
                p.getStatus(), p.getTransactionRef(), p.getStripePaymentIntentId(),
                p.getCreatedAt(), p.getCompletedAt()
            );
        }
    }

    public static AuctionDetailResponse from(
        Auction a, List<Bid> bids, Payment payment, Long viewerId
    ) {
        boolean isFinder = viewerId != null && a.getFinder().getId().equals(viewerId);
        boolean isCurrentHighBidder = viewerId != null && a.getCurrentBidder() != null
            && a.getCurrentBidder().getId().equals(viewerId);
        boolean isWinner = viewerId != null && a.getWinner() != null
            && a.getWinner().getId().equals(viewerId);

        List<String> photoUrls = a.getFoundReport().getPhotos().stream()
            .map(fn -> "/api/uploads/reports/" + a.getFoundReport().getId() + "/" + fn)
            .toList();

        // Reveal contacts to finder + winner once auction has ended (so they can coordinate
        // a meet-up before payment, like in-person trades on OLX/Carousell).
        ContactExchange contacts = null;
        boolean endedOrAfter = a.getStatus() == AuctionStatus.ENDED
            || a.getStatus() == AuctionStatus.PAID
            || a.getStatus() == AuctionStatus.COMPLETED;
        if (endedOrAfter && (isFinder || isWinner) && a.getWinner() != null) {
            // Honour the finder's contact preference — only expose channels they opted in to.
            ContactPreference pref = a.getFoundReport().getContactPreference();
            String finderEmail = (pref == ContactPreference.EMAIL || pref == ContactPreference.BOTH) ? a.getFinder().getEmail() : null;
            String finderPhone = (pref == ContactPreference.PHONE || pref == ContactPreference.BOTH) ? a.getFoundReport().getContactPhone() : null;
            contacts = new ContactExchange(finderEmail, finderPhone, a.getWinner().getEmail());
        }

        return new AuctionDetailResponse(
            a.getId(),
            a.getFoundReport().getId(),
            a.getFoundReport().getTitle(),
            a.getFoundReport().getDescription(),
            photoUrls,
            a.getFinder().getName(),
            a.getFinder().getId(),
            a.getStartingPrice(),
            a.getMinimumBidIncrement(),
            a.getCurrentBid(),
            a.getCurrentBidder() == null ? null : a.getCurrentBidder().getName(),
            a.getCurrentBidder() == null ? null : a.getCurrentBidder().getId(),
            a.getFinalPrice(),
            a.getWinner() == null ? null : a.getWinner().getName(),
            a.getWinner() == null ? null : a.getWinner().getId(),
            a.getStartsAt(),
            a.getEndsAt(),
            a.getStatus(),
            isFinder,
            isCurrentHighBidder,
            isWinner,
            a.getPaymentDeadline(),
            a.getFinderConfirmedAt(),
            a.getWinnerConfirmedAt(),
            bids.stream().map(BidEntry::from).toList(),
            payment == null ? null : PaymentSnapshot.from(payment),
            contacts
        );
    }
}
