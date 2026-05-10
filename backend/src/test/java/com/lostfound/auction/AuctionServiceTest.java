package com.lostfound.auction;

import com.lostfound.auction.dto.PlaceBidRequest;
import com.lostfound.auction.dto.StartAuctionRequest;
import com.lostfound.auth.AccountStatus;
import com.lostfound.auth.User;
import com.lostfound.auth.UserRole;
import com.lostfound.claim.ClaimRequestRepository;
import com.lostfound.claim.ClaimStatus;
import com.lostfound.common.ApiException;
import com.lostfound.lostfound.ContactPreference;
import com.lostfound.lostfound.ItemCategory;
import com.lostfound.lostfound.LostFoundReport;
import com.lostfound.lostfound.LostFoundReportRepository;
import com.lostfound.lostfound.ReportStatus;
import com.lostfound.lostfound.ReportType;
import com.lostfound.notification.NotificationService;
import com.stripe.model.PaymentIntent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuctionServiceTest {

    @Mock AuctionRepository auctionRepo;
    @Mock BidRepository bidRepo;
    @Mock PaymentRepository paymentRepo;
    @Mock LostFoundReportRepository reportRepo;
    @Mock ClaimRequestRepository claimRepo;
    @Mock StripeService stripe;
    @Mock NotificationService notifications;
    @Mock PaymentAuditService paymentAudit;

    AuctionService service;

    User finder;
    User bidder1;
    User bidder2;
    LostFoundReport oldFound;

    @BeforeEach
    void setup() {
        service = new AuctionService(auctionRepo, bidRepo, paymentRepo, reportRepo, claimRepo, stripe, notifications, paymentAudit);
        finder = userOf(1L, "finder@x.edu", "Finder");
        bidder1 = userOf(2L, "b1@x.edu", "Bidder1");
        bidder2 = userOf(3L, "b2@x.edu", "Bidder2");
        oldFound = makeFound(10L, finder, ReportStatus.ACTIVE, Instant.now().minus(15, ChronoUnit.DAYS));
    }

    // ---------- startAuction ----------

    @Test
    void startAuction_rejectsBeforeEligibilityWindow() {
        // Just-posted report — under any reasonable eligibility window.
        LostFoundReport fresh = makeFound(11L, finder, ReportStatus.ACTIVE, Instant.now());
        when(reportRepo.findById(11L)).thenReturn(Optional.of(fresh));

        assertThatThrownBy(() -> service.startAuction(11L,
                new StartAuctionRequest(new BigDecimal("100"), new BigDecimal("10"), 3), finder))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("eligible for auction after");
    }

    @Test
    void startAuction_rejectsNonOwner() {
        when(reportRepo.findById(10L)).thenReturn(Optional.of(oldFound));

        assertThatThrownBy(() -> service.startAuction(10L,
                new StartAuctionRequest(new BigDecimal("100"), new BigDecimal("10"), 3), bidder1))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("Only the finder");
    }

    @Test
    void startAuction_rejectsIfAcceptedClaimExists() {
        when(reportRepo.findById(10L)).thenReturn(Optional.of(oldFound));
        when(claimRepo.findByFoundReport_IdAndStatus(10L, ClaimStatus.ACCEPTED))
            .thenReturn(List.of(new com.lostfound.claim.ClaimRequest()));

        assertThatThrownBy(() -> service.startAuction(10L,
                new StartAuctionRequest(new BigDecimal("100"), new BigDecimal("10"), 3), finder))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("accepted claim");
    }

    @Test
    void startAuction_rejectsDuplicateAuction() {
        when(reportRepo.findById(10L)).thenReturn(Optional.of(oldFound));
        when(claimRepo.findByFoundReport_IdAndStatus(10L, ClaimStatus.ACCEPTED))
            .thenReturn(List.of());
        when(auctionRepo.findByFoundReport_Id(10L)).thenReturn(Optional.of(new Auction()));

        assertThatThrownBy(() -> service.startAuction(10L,
                new StartAuctionRequest(new BigDecimal("100"), new BigDecimal("10"), 3), finder))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("already has an auction");
    }

    @Test
    void startAuction_happyPath_setsReportToInAuction() {
        when(reportRepo.findById(10L)).thenReturn(Optional.of(oldFound));
        when(claimRepo.findByFoundReport_IdAndStatus(10L, ClaimStatus.ACCEPTED)).thenReturn(List.of());
        when(auctionRepo.findByFoundReport_Id(10L)).thenReturn(Optional.empty());
        when(auctionRepo.save(any(Auction.class))).thenAnswer(inv -> {
            Auction a = inv.getArgument(0);
            setField(a, "id", 50L);
            return a;
        });

        service.startAuction(10L, new StartAuctionRequest(new BigDecimal("100"), new BigDecimal("10"), 3), finder);

        assertThat(oldFound.getStatus()).isEqualTo(ReportStatus.IN_AUCTION);
    }

    // ---------- placeBid ----------

    @Test
    void placeBid_rejectsSelfBid() {
        Auction a = liveAuction(50L);
        when(auctionRepo.findById(50L)).thenReturn(Optional.of(a));

        assertThatThrownBy(() -> service.placeBid(50L, new PlaceBidRequest(new BigDecimal("200")), finder))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("cannot bid on your own");
    }

    @Test
    void placeBid_firstBidMustBeAtLeastStartingPrice() {
        Auction a = liveAuction(50L);
        when(auctionRepo.findById(50L)).thenReturn(Optional.of(a));

        assertThatThrownBy(() -> service.placeBid(50L, new PlaceBidRequest(new BigDecimal("50")), bidder1))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("starting price");
    }

    @Test
    void placeBid_subsequentBidMustExceedCurrent() {
        Auction a = liveAuction(50L);
        a.setCurrentBid(new BigDecimal("200"));
        a.setCurrentBidder(bidder1);
        when(auctionRepo.findById(50L)).thenReturn(Optional.of(a));

        // Need at least 200 + 10 = 210; bidding 205 should fail
        assertThatThrownBy(() -> service.placeBid(50L, new PlaceBidRequest(new BigDecimal("205")), bidder2))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("at least PKR 210");
    }

    @Test
    void placeBid_notifiesPreviousHighBidder() {
        Auction a = liveAuction(50L);
        a.setCurrentBid(new BigDecimal("200"));
        a.setCurrentBidder(bidder1);
        // bidder1's prior bid lives in the bid history — the notification loop
        // walks that history to notify all distinct previous bidders.
        Bid prior = new Bid();
        setField(prior, "id", 1L);
        prior.setAuction(a);
        prior.setBidder(bidder1);
        prior.setAmount(new BigDecimal("200"));
        when(auctionRepo.findById(50L)).thenReturn(Optional.of(a));
        when(bidRepo.findByAuction_IdOrderByPlacedAtDesc(50L)).thenReturn(List.of(prior));
        when(paymentRepo.findByAuction_Id(50L)).thenReturn(Optional.empty());

        service.placeBid(50L, new PlaceBidRequest(new BigDecimal("250")), bidder2);

        assertThat(a.getCurrentBid()).isEqualByComparingTo("250");
        assertThat(a.getCurrentBidder()).isEqualTo(bidder2);
        verify(notifications).notify(eqUser(bidder1), any(), any(), any(), any());
    }

    @Test
    void placeBid_rejectsAfterAuctionEnded() {
        Auction a = liveAuction(50L);
        a.setEndsAt(Instant.now().minus(1, ChronoUnit.HOURS));
        when(auctionRepo.findById(50L)).thenReturn(Optional.of(a));

        assertThatThrownBy(() -> service.placeBid(50L, new PlaceBidRequest(new BigDecimal("200")), bidder1))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("not accepting bids");
        // Auction should have been auto-ended
        assertThat(a.getStatus()).isEqualTo(AuctionStatus.ENDED);
    }

    // ---------- payment ----------

    @Test
    void createPaymentIntent_onlyWinnerMayPay() {
        Auction a = liveAuction(50L);
        a.setStatus(AuctionStatus.ENDED);
        a.setWinner(bidder1);
        a.setFinalPrice(new BigDecimal("500"));
        when(auctionRepo.findById(50L)).thenReturn(Optional.of(a));

        assertThatThrownBy(() -> service.createPaymentIntent(50L, bidder2))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("Only the winner");
    }

    @Test
    void createPaymentIntent_rejectsBeforeEnded() {
        Auction a = liveAuction(50L);
        a.setWinner(bidder1);
        when(auctionRepo.findById(50L)).thenReturn(Optional.of(a));

        assertThatThrownBy(() -> service.createPaymentIntent(50L, bidder1))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("after the auction ends");
    }

    // ---------- UC-18 confirm completion ----------

    @Test
    void confirm_nonPartyForbidden() {
        Auction a = liveAuction(50L);
        a.setStatus(AuctionStatus.PAID);
        a.setWinner(bidder1);
        when(auctionRepo.findById(50L)).thenReturn(Optional.of(a));

        assertThatThrownBy(() -> service.confirmCompletion(50L, bidder2))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("Only the finder or winner");
    }

    @Test
    void confirm_singleSideKeepsPaid() {
        Auction a = liveAuction(50L);
        a.setStatus(AuctionStatus.PAID);
        a.setWinner(bidder1);
        when(auctionRepo.findById(50L)).thenReturn(Optional.of(a));
        when(bidRepo.findByAuction_IdOrderByPlacedAtDesc(50L)).thenReturn(List.of());
        when(paymentRepo.findByAuction_Id(50L)).thenReturn(Optional.empty());

        service.confirmCompletion(50L, finder);

        assertThat(a.getFinderConfirmedAt()).isNotNull();
        assertThat(a.getWinnerConfirmedAt()).isNull();
        assertThat(a.getStatus()).isEqualTo(AuctionStatus.PAID);
    }

    @Test
    void confirm_bothSidesCloseAuctionAndMarkReportReturned() {
        Auction a = liveAuction(50L);
        a.setStatus(AuctionStatus.PAID);
        a.setWinner(bidder1);
        a.setFinderConfirmedAt(Instant.now());
        when(auctionRepo.findById(50L)).thenReturn(Optional.of(a));
        when(bidRepo.findByAuction_IdOrderByPlacedAtDesc(50L)).thenReturn(List.of());
        when(paymentRepo.findByAuction_Id(50L)).thenReturn(Optional.empty());

        service.confirmCompletion(50L, bidder1);

        assertThat(a.getStatus()).isEqualTo(AuctionStatus.COMPLETED);
        assertThat(a.getFoundReport().getStatus()).isEqualTo(ReportStatus.RETURNED);
        verify(notifications).notify(eqUser(finder), any(), any(), any(), any());
    }

    // ---------- helpers ----------

    private Auction liveAuction(Long id) {
        Auction a = new Auction();
        setField(a, "id", id);
        a.setFoundReport(oldFound);
        a.setFinder(finder);
        a.setStartingPrice(new BigDecimal("100"));
        a.setMinimumBidIncrement(new BigDecimal("10"));
        a.setStartsAt(Instant.now().minus(1, ChronoUnit.HOURS));
        a.setEndsAt(Instant.now().plus(1, ChronoUnit.DAYS));
        a.setStatus(AuctionStatus.LIVE);
        return a;
    }

    private static User eqUser(User u) {
        return org.mockito.ArgumentMatchers.argThat(arg -> arg != null && arg.getId().equals(u.getId()));
    }

    private static User userOf(Long id, String email, String name) {
        User u = new User();
        setField(u, "id", id);
        u.setEmail(email);
        u.setName(name);
        u.setPasswordHash("x");
        u.setRole(UserRole.STUDENT);
        u.setAccountStatus(AccountStatus.ACTIVE);
        u.setJoinDate(Instant.now());
        return u;
    }

    private static LostFoundReport makeFound(Long id, User owner, ReportStatus status, Instant createdAt) {
        LostFoundReport r = new LostFoundReport();
        setField(r, "id", id);
        r.setOwner(owner);
        r.setType(ReportType.FOUND);
        r.setTitle("Black water bottle");
        r.setCategory(ItemCategory.WATER_BOTTLE);
        r.setDescription("Hydroflask");
        r.setLocation("Library");
        r.setItemDate(LocalDateTime.now());
        r.setContactPreference(ContactPreference.EMAIL);
        r.setStatus(status);
        r.setVerificationQuestions(new ArrayList<>(List.of("Q1")));
        setField(r, "createdAt", createdAt);
        setField(r, "updatedAt", createdAt);
        return r;
    }

    private static void setField(Object target, String fieldName, Object value) {
        try {
            Field f = findField(target.getClass(), fieldName);
            f.setAccessible(true);
            f.set(target, value);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static Field findField(Class<?> c, String name) throws NoSuchFieldException {
        while (c != null && c != Object.class) {
            try { return c.getDeclaredField(name); } catch (NoSuchFieldException ignored) { }
            c = c.getSuperclass();
        }
        throw new NoSuchFieldException(name);
    }
}
