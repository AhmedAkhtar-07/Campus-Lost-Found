package com.lostfound.auction;

import com.lostfound.auth.User;
import com.lostfound.lostfound.LostFoundReport;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "auctions")
public class Auction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "found_report_id", nullable = false, unique = true)
    private LostFoundReport foundReport;

    /** Convenience: who started the auction (FOUND owner). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "finder_id", nullable = false)
    private User finder;

    /** Floor price set by the finder (PKR). */
    @Column(name = "starting_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal startingPrice;

    /** Minimum bid increment over the current bid (PKR). */
    @Column(name = "minimum_bid_increment", nullable = false, precision = 12, scale = 2)
    private BigDecimal minimumBidIncrement;

    /** Current highest bid (PKR). Null until first bid. */
    @Column(name = "current_bid", precision = 12, scale = 2)
    private BigDecimal currentBid;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_bidder_id")
    private User currentBidder;

    /** Final price = currentBid at endsAt. Set when auction ends. */
    @Column(name = "final_price", precision = 12, scale = 2)
    private BigDecimal finalPrice;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "winner_id")
    private User winner;

    @Column(name = "starts_at", nullable = false, updatable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AuctionStatus status = AuctionStatus.LIVE;

    /** UC-17 payment window: winner must pay before this time, else forfeit. Set when status → ENDED. */
    @Column(name = "payment_deadline")
    private Instant paymentDeadline;

    /** UC-18 confirm-completion (mirror barter). */
    @Column(name = "finder_confirmed_at")
    private Instant finderConfirmedAt;

    @Column(name = "winner_confirmed_at")
    private Instant winnerConfirmedAt;

    @PrePersist
    void onCreate() { if (startsAt == null) startsAt = Instant.now(); }

    public Long getId() { return id; }

    public LostFoundReport getFoundReport() { return foundReport; }
    public void setFoundReport(LostFoundReport foundReport) { this.foundReport = foundReport; }

    public User getFinder() { return finder; }
    public void setFinder(User finder) { this.finder = finder; }

    public BigDecimal getStartingPrice() { return startingPrice; }
    public void setStartingPrice(BigDecimal startingPrice) { this.startingPrice = startingPrice; }

    public BigDecimal getMinimumBidIncrement() { return minimumBidIncrement; }
    public void setMinimumBidIncrement(BigDecimal v) { this.minimumBidIncrement = v; }

    public BigDecimal getCurrentBid() { return currentBid; }
    public void setCurrentBid(BigDecimal currentBid) { this.currentBid = currentBid; }

    public User getCurrentBidder() { return currentBidder; }
    public void setCurrentBidder(User currentBidder) { this.currentBidder = currentBidder; }

    public BigDecimal getFinalPrice() { return finalPrice; }
    public void setFinalPrice(BigDecimal finalPrice) { this.finalPrice = finalPrice; }

    public User getWinner() { return winner; }
    public void setWinner(User winner) { this.winner = winner; }

    public Instant getStartsAt() { return startsAt; }
    public void setStartsAt(Instant startsAt) { this.startsAt = startsAt; }

    public Instant getEndsAt() { return endsAt; }
    public void setEndsAt(Instant endsAt) { this.endsAt = endsAt; }

    public AuctionStatus getStatus() { return status; }
    public void setStatus(AuctionStatus status) { this.status = status; }

    public Instant getPaymentDeadline() { return paymentDeadline; }
    public void setPaymentDeadline(Instant t) { this.paymentDeadline = t; }

    public Instant getFinderConfirmedAt() { return finderConfirmedAt; }
    public void setFinderConfirmedAt(Instant t) { this.finderConfirmedAt = t; }

    public Instant getWinnerConfirmedAt() { return winnerConfirmedAt; }
    public void setWinnerConfirmedAt(Instant t) { this.winnerConfirmedAt = t; }
}
