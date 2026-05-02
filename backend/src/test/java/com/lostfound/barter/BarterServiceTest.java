package com.lostfound.barter;

import com.lostfound.auth.AccountStatus;
import com.lostfound.auth.User;
import com.lostfound.auth.UserRole;
import com.lostfound.barter.dto.BarterListingRequest;
import com.lostfound.barter.dto.BarterOfferResponse;
import com.lostfound.barter.dto.BarterOfferSubmitRequest;
import com.lostfound.common.ApiException;
import com.lostfound.common.StorageService;
import com.lostfound.lostfound.ContactPreference;
import com.lostfound.lostfound.ItemCategory;
import com.lostfound.notification.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.time.Instant;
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
class BarterServiceTest {

    @Mock BarterListingRepository listingRepo;
    @Mock BarterOfferRepository offerRepo;
    @Mock StorageService storage;
    @Mock NotificationService notifications;

    BarterService service;

    User owner;
    User offerer;
    User other;
    BarterListing listing;

    @BeforeEach
    void setup() {
        service = new BarterService(listingRepo, offerRepo, storage, notifications);
        owner = userOf(1L, "owner@x.edu", "Owner");
        offerer = userOf(2L, "offerer@x.edu", "Offerer");
        other = userOf(3L, "other@x.edu", "Other");
        listing = makeListing(10L, owner, BarterListingStatus.ACTIVE);
    }

    // ---------- Submit offer ----------

    @Test
    void submit_cannotOfferOnOwnListing() {
        when(listingRepo.findById(10L)).thenReturn(Optional.of(listing));

        assertThatThrownBy(() -> service.submit(10L, validOfferReq(), owner))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("cannot offer on your own");
    }

    @Test
    void submit_rejectsInactiveListing() {
        listing.setStatus(BarterListingStatus.AGREED);
        when(listingRepo.findById(10L)).thenReturn(Optional.of(listing));

        assertThatThrownBy(() -> service.submit(10L, validOfferReq(), offerer))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("not open");
    }

    @Test
    void submit_rejectsDuplicateOffer() {
        when(listingRepo.findById(10L)).thenReturn(Optional.of(listing));
        when(offerRepo.findByListing_IdAndOfferer_Id(10L, 2L))
            .thenReturn(Optional.of(pendingOffer(50L, listing, offerer)));

        assertThatThrownBy(() -> service.submit(10L, validOfferReq(), offerer))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("already have an offer");
    }

    @Test
    void submit_savesAndNotifiesOwner() {
        when(listingRepo.findById(10L)).thenReturn(Optional.of(listing));
        when(offerRepo.findByListing_IdAndOfferer_Id(10L, 2L)).thenReturn(Optional.empty());
        when(offerRepo.save(any(BarterOffer.class))).thenAnswer(inv -> {
            BarterOffer o = inv.getArgument(0);
            setField(o, "id", 99L);
            setField(o, "createdAt", Instant.now());
            return o;
        });

        BarterOfferResponse resp = service.submit(10L, validOfferReq(), offerer);

        assertThat(resp.status()).isEqualTo(BarterOfferStatus.PENDING);
        verify(notifications).notify(eqUser(owner), any(), any(), any(), any());
    }

    // ---------- Accept ----------

    @Test
    void accept_onlyOwnerMayAccept() {
        BarterOffer o = pendingOffer(50L, listing, offerer);
        when(offerRepo.findById(50L)).thenReturn(Optional.of(o));

        assertThatThrownBy(() -> service.accept(50L, other))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("Only the listing owner");
    }

    @Test
    void accept_movesListingToAgreedAndAutoRejectsSiblings() {
        BarterOffer accepted = pendingOffer(50L, listing, offerer);
        BarterOffer sibling = pendingOffer(51L, listing, other);
        when(offerRepo.findById(50L)).thenReturn(Optional.of(accepted));
        when(offerRepo.findByListing_IdAndStatus(10L, BarterOfferStatus.PENDING))
            .thenReturn(new ArrayList<>(List.of(accepted, sibling)));

        BarterOfferResponse resp = service.accept(50L, owner);

        assertThat(resp.status()).isEqualTo(BarterOfferStatus.ACCEPTED);
        assertThat(listing.getStatus()).isEqualTo(BarterListingStatus.AGREED);
        assertThat(sibling.getStatus()).isEqualTo(BarterOfferStatus.REJECTED);
        assertThat(sibling.getRejectionReason()).isEqualTo(BarterRejectReason.ANOTHER_OFFER_ACCEPTED);
        // Notifications: one to accepted offerer, one to sibling
        verify(notifications, org.mockito.Mockito.atLeast(2))
            .notify(any(), any(), any(), any(), any());
    }

    @Test
    void accept_rejectsAlreadyResponded() {
        BarterOffer o = pendingOffer(50L, listing, offerer);
        o.setStatus(BarterOfferStatus.REJECTED);
        when(offerRepo.findById(50L)).thenReturn(Optional.of(o));

        assertThatThrownBy(() -> service.accept(50L, owner))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("already");
    }

    // ---------- Reject ----------

    @Test
    void reject_onlyOwnerMayReject() {
        BarterOffer o = pendingOffer(50L, listing, offerer);
        when(offerRepo.findById(50L)).thenReturn(Optional.of(o));

        assertThatThrownBy(() -> service.reject(50L, BarterRejectReason.NOT_INTERESTED, other))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("Only the listing owner");
    }

    // ---------- Withdraw ----------

    @Test
    void withdraw_onlyOffererMayWithdraw() {
        BarterOffer o = pendingOffer(50L, listing, offerer);
        when(offerRepo.findById(50L)).thenReturn(Optional.of(o));

        assertThatThrownBy(() -> service.withdraw(50L, owner))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("Only the offerer");
    }

    @Test
    void withdraw_setsStatusWithdrawn() {
        BarterOffer o = pendingOffer(50L, listing, offerer);
        when(offerRepo.findById(50L)).thenReturn(Optional.of(o));

        BarterOfferResponse resp = service.withdraw(50L, offerer);
        assertThat(resp.status()).isEqualTo(BarterOfferStatus.WITHDRAWN);
    }

    // ---------- UC-14 confirm completion ----------

    @Test
    void confirm_nonPartyForbidden() {
        BarterOffer o = pendingOffer(50L, listing, offerer);
        o.setStatus(BarterOfferStatus.ACCEPTED);
        listing.setStatus(BarterListingStatus.AGREED);
        when(offerRepo.findById(50L)).thenReturn(Optional.of(o));

        assertThatThrownBy(() -> service.confirmCompletion(50L, other))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("not a party");
    }

    @Test
    void confirm_rejectsNonAcceptedOffer() {
        BarterOffer o = pendingOffer(50L, listing, offerer);
        when(offerRepo.findById(50L)).thenReturn(Optional.of(o));

        assertThatThrownBy(() -> service.confirmCompletion(50L, owner))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("Only an accepted offer");
    }

    @Test
    void confirm_singleSideKeepsListingAgreed() {
        BarterOffer o = pendingOffer(50L, listing, offerer);
        o.setStatus(BarterOfferStatus.ACCEPTED);
        listing.setStatus(BarterListingStatus.AGREED);
        when(offerRepo.findById(50L)).thenReturn(Optional.of(o));

        service.confirmCompletion(50L, owner);

        assertThat(o.getOwnerConfirmedAt()).isNotNull();
        assertThat(o.getOffererConfirmedAt()).isNull();
        assertThat(listing.getStatus()).isEqualTo(BarterListingStatus.AGREED);
        verify(notifications, never()).notify(any(), any(), any(), any(), any());
    }

    @Test
    void confirm_bothSidesCloseListingAndNotifyOtherParty() {
        BarterOffer o = pendingOffer(50L, listing, offerer);
        o.setStatus(BarterOfferStatus.ACCEPTED);
        o.setOwnerConfirmedAt(Instant.now());
        listing.setStatus(BarterListingStatus.AGREED);
        when(offerRepo.findById(50L)).thenReturn(Optional.of(o));

        service.confirmCompletion(50L, offerer);

        assertThat(o.getOffererConfirmedAt()).isNotNull();
        assertThat(listing.getStatus()).isEqualTo(BarterListingStatus.COMPLETED);
        // Notify the *other* side (owner)
        verify(notifications).notify(eqUser(owner), any(), any(), any(), any());
    }

    @Test
    void confirm_idempotentAfterCompleted() {
        BarterOffer o = pendingOffer(50L, listing, offerer);
        o.setStatus(BarterOfferStatus.ACCEPTED);
        Instant ownerTs = Instant.now().minusSeconds(60);
        Instant offererTs = Instant.now().minusSeconds(30);
        o.setOwnerConfirmedAt(ownerTs);
        o.setOffererConfirmedAt(offererTs);
        listing.setStatus(BarterListingStatus.COMPLETED);
        when(offerRepo.findById(50L)).thenReturn(Optional.of(o));

        service.confirmCompletion(50L, owner);

        // Timestamps unchanged, no extra notify
        assertThat(o.getOwnerConfirmedAt()).isEqualTo(ownerTs);
        assertThat(o.getOffererConfirmedAt()).isEqualTo(offererTs);
        verify(notifications, never()).notify(any(), any(), any(), any(), any());
    }

    // ---------- helpers ----------

    private BarterOfferSubmitRequest validOfferReq() {
        return new BarterOfferSubmitRequest("Calculator", ItemCategory.ELECTRONICS, "fx-991ES, working");
    }

    private static User eqUser(User u) {
        return org.mockito.ArgumentMatchers.argThat(arg -> arg != null && arg.getId().equals(u.getId()));
    }

    private static BarterOffer pendingOffer(Long id, BarterListing listing, User offerer) {
        BarterOffer o = new BarterOffer();
        setField(o, "id", id);
        o.setListing(listing);
        o.setOfferer(offerer);
        o.setOfferTitle("Item");
        o.setOfferCategory(ItemCategory.OTHER);
        o.setOfferDescription("desc");
        o.setStatus(BarterOfferStatus.PENDING);
        // M7: server-side accept guard requires at least one photo on the offer.
        o.setPhotos(new ArrayList<>(List.of("offer-photo.jpg")));
        setField(o, "createdAt", Instant.now());
        return o;
    }

    private static BarterListing makeListing(Long id, User owner, BarterListingStatus status) {
        BarterListing l = new BarterListing();
        setField(l, "id", id);
        l.setOwner(owner);
        l.setTitle("Casio fx-991ES");
        l.setCategory(ItemCategory.ELECTRONICS);
        l.setDescription("Working calculator");
        l.setLocation("Library");
        l.setWantsCategory(ItemCategory.BOOKS);
        l.setWantsDescription("Discrete maths textbook");
        l.setContactPreference(ContactPreference.EMAIL);
        l.setStatus(status);
        setField(l, "createdAt", Instant.now());
        setField(l, "updatedAt", Instant.now());
        return l;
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
