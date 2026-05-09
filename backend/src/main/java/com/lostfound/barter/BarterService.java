package com.lostfound.barter;

import com.lostfound.auth.User;
import com.lostfound.barter.dto.BarterListingDetailResponse;
import com.lostfound.barter.dto.BarterListingDetailResponse.AcceptedOfferSnapshot;
import com.lostfound.barter.dto.BarterListingDetailResponse.IncomingOffer;
import com.lostfound.barter.dto.BarterListingRequest;
import com.lostfound.barter.dto.BarterListingResponse;
import com.lostfound.barter.dto.BarterOfferResponse;
import com.lostfound.barter.dto.BarterOfferSubmitRequest;
import com.lostfound.barter.dto.BarterOfferSummary;
import com.lostfound.common.ApiException;
import com.lostfound.common.StorageService;
import com.lostfound.lostfound.ContactPreference;
import com.lostfound.lostfound.ItemCategory;
import com.lostfound.notification.NotificationService;
import com.lostfound.notification.NotificationType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class BarterService {

    private static final int MAX_PHOTOS = 5;

    private final BarterListingRepository listingRepo;
    private final BarterOfferRepository offerRepo;
    private final StorageService storage;
    private final NotificationService notifications;

    public BarterService(
        BarterListingRepository listingRepo,
        BarterOfferRepository offerRepo,
        StorageService storage,
        NotificationService notifications
    ) {
        this.listingRepo = listingRepo;
        this.offerRepo = offerRepo;
        this.storage = storage;
        this.notifications = notifications;
    }

    // ========== Listings ==========

    @Transactional
    public BarterListingResponse create(BarterListingRequest req, User owner) {
        BarterListing l = new BarterListing();
        l.setOwner(owner);
        l.setTitle(req.title().trim());
        l.setCategory(req.category());
        l.setDescription(req.description().trim());
        l.setLocation(req.location() == null ? null : req.location().trim());
        l.setItemCondition(req.itemCondition() == null || req.itemCondition().isBlank()
            ? null : req.itemCondition().trim());
        l.setWantsCategory(req.wantsCategory());
        l.setWantsDescription(req.wantsDescription().trim());
        l.setContactPreference(req.contactPreference());
        l.setContactPhone(normalizePhone(req.contactPreference(), req.contactPhone()));
        l.setStatus(BarterListingStatus.ACTIVE);
        return BarterListingResponse.from(listingRepo.save(l), true, null);
    }

    @Transactional
    public BarterListingResponse update(Long id, BarterListingRequest req, User owner) {
        BarterListing l = mustOwnListing(id, owner);
        if (l.getStatus() != BarterListingStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "Cannot edit a listing in status " + l.getStatus());
        }
        if (!offerRepo.findByListing_IdAndStatus(l.getId(), BarterOfferStatus.PENDING).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Resolve pending offers before editing this listing.");
        }
        l.setTitle(req.title().trim());
        l.setCategory(req.category());
        l.setDescription(req.description().trim());
        l.setLocation(req.location() == null ? null : req.location().trim());
        l.setItemCondition(req.itemCondition() == null || req.itemCondition().isBlank()
            ? null : req.itemCondition().trim());
        l.setWantsCategory(req.wantsCategory());
        l.setWantsDescription(req.wantsDescription().trim());
        l.setContactPreference(req.contactPreference());
        l.setContactPhone(normalizePhone(req.contactPreference(), req.contactPhone()));
        return BarterListingResponse.from(l, true, null);
    }

    @Transactional
    public void cancel(Long id, User owner) {
        BarterListing l = mustOwnListing(id, owner);
        if (l.getStatus() != BarterListingStatus.ACTIVE && l.getStatus() != BarterListingStatus.AGREED) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Cannot cancel a listing in status " + l.getStatus());
        }
        BarterListingStatus previous = l.getStatus();
        l.setStatus(BarterListingStatus.CANCELLED);

        // Auto-reject pending offers and notify them.
        for (BarterOffer o : offerRepo.findByListing_IdAndStatus(l.getId(), BarterOfferStatus.PENDING)) {
            o.setStatus(BarterOfferStatus.REJECTED);
            o.setRejectionReason(BarterRejectReason.OTHER);
            o.setRespondedAt(Instant.now());
            notifications.notify(
                o.getOfferer(),
                NotificationType.BARTER_OFFER_AUTO_REJECTED,
                "Listing cancelled: \"" + l.getTitle() + "\"",
                "The owner cancelled the barter listing.",
                "/barter/" + l.getId()
            );
        }

        // If we were AGREED, also notify the accepted offerer the deal fell through.
        if (previous == BarterListingStatus.AGREED) {
            offerRepo.findByListing_IdAndStatus(l.getId(), BarterOfferStatus.ACCEPTED)
                .stream().findFirst().ifPresent(accepted ->
                    notifications.notify(
                        accepted.getOfferer(),
                        NotificationType.BARTER_OFFER_AUTO_REJECTED,
                        "Trade cancelled: \"" + l.getTitle() + "\"",
                        "The owner cancelled before the trade was completed.",
                        "/barter/" + l.getId()
                    )
                );
        }
    }

    @Transactional
    public BarterListingResponse uploadListingPhotos(Long id, List<MultipartFile> files, User owner) {
        BarterListing l = mustOwnListing(id, owner);
        if (files == null || files.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No files uploaded.");
        }
        if (l.getPhotos().size() + files.size() > MAX_PHOTOS) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "A listing can have at most " + MAX_PHOTOS + " photos.");
        }
        for (MultipartFile f : files) {
            l.getPhotos().add(storage.saveBarterListingPhoto(l.getId(), f));
        }
        return BarterListingResponse.from(l, true, null);
    }

    @Transactional
    public BarterListingResponse removeListingPhoto(Long id, String filename, User owner) {
        BarterListing l = mustOwnListing(id, owner);
        if (l.getPhotos().size() <= 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "Listings must keep at least one photo. Add another before removing this one.");
        }
        if (!l.getPhotos().remove(filename)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Photo not found on this listing.");
        }
        storage.deleteBarterListingPhoto(id, filename);
        return BarterListingResponse.from(l, true, null);
    }

    @Transactional(readOnly = true)
    public Page<BarterListingResponse> browse(ItemCategory category, String q, String condition,
                                              int page, int size, User viewer) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        Specification<BarterListing> spec = (root, cq, cb) -> {
            List<Predicate> preds = new ArrayList<>();
            preds.add(cb.equal(root.get("status"), BarterListingStatus.ACTIVE));
            // UC-20: hide content from blocked users on the public feed.
            preds.add(cb.equal(root.get("owner").get("accountStatus"),
                com.lostfound.auth.AccountStatus.ACTIVE));
            if (category != null) preds.add(cb.equal(root.get("category"), category));
            if (condition != null && !condition.isBlank()) {
                // Case-insensitive equality on the free-text condition field.
                preds.add(cb.equal(cb.lower(root.get("itemCondition")),
                    condition.trim().toLowerCase()));
            }
            if (q != null && !q.isBlank()) {
                // Word-prefix match (pad with leading space) so "pen" doesn't match "open".
                String like = "% " + q.trim().toLowerCase() + "%";
                preds.add(cb.or(
                    cb.like(cb.lower(cb.concat(cb.literal(" "), root.get("title"))), like),
                    cb.like(cb.lower(cb.concat(cb.literal(" "), root.get("description"))), like),
                    cb.like(cb.lower(cb.concat(cb.literal(" "), root.get("wantsDescription"))), like)
                ));
            }
            cq.orderBy(cb.desc(root.get("createdAt")));
            return cb.and(preds.toArray(new Predicate[0]));
        };
        // Preload viewer's offers to populate per-listing offer status without N+1.
        java.util.Map<Long, BarterOfferStatus> viewerOffers = (viewer == null)
            ? java.util.Map.of()
            : offerRepo.findByOfferer_IdOrderByCreatedAtDesc(viewer.getId()).stream()
                .collect(java.util.stream.Collectors.toMap(
                    o -> o.getListing().getId(), BarterOffer::getStatus, (a, b) -> a));
        return listingRepo.findAll(spec, pageable)
            .map(l -> BarterListingResponse.from(
                l,
                viewer != null && l.getOwner().getId().equals(viewer.getId()),
                viewerOffers.get(l.getId())
            ));
    }

    @Transactional(readOnly = true)
    public List<BarterListingResponse> mine(User owner) {
        return listingRepo.findByOwner_IdOrderByCreatedAtDesc(owner.getId())
            .stream().map(l -> BarterListingResponse.from(l, true, null)).toList();
    }

    @Transactional(readOnly = true)
    public BarterListingDetailResponse getDetail(Long id, User viewer) {
        BarterListing l = listingRepo.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Listing not found."));
        boolean isOwner = viewer != null && l.getOwner().getId().equals(viewer.getId());

        BarterOfferStatus viewerOffer = null;
        if (viewer != null && !isOwner) {
            viewerOffer = offerRepo.findByListing_IdAndOfferer_Id(l.getId(), viewer.getId())
                .map(BarterOffer::getStatus).orElse(null);
        }

        List<IncomingOffer> incoming = List.of();
        if (isOwner) {
            incoming = offerRepo.findByListing_Owner_IdOrderByCreatedAtDesc(viewer.getId())
                .stream()
                .filter(o -> o.getListing().getId().equals(l.getId()))
                .map(IncomingOffer::from)
                .toList();
        }

        AcceptedOfferSnapshot accepted = null;
        if (l.getStatus() == BarterListingStatus.AGREED || l.getStatus() == BarterListingStatus.COMPLETED) {
            BarterOffer acc = offerRepo.findByListing_IdAndStatus(l.getId(), BarterOfferStatus.ACCEPTED)
                .stream().findFirst().orElse(null);
            if (acc != null && (isOwner || (viewer != null && acc.getOfferer().getId().equals(viewer.getId())))) {
                accepted = AcceptedOfferSnapshot.from(acc, l);
            }
        }

        return BarterListingDetailResponse.of(l, viewerOffer, isOwner, incoming, accepted);
    }

    // ========== Offers ==========

    @Transactional
    public BarterOfferResponse submit(Long listingId, BarterOfferSubmitRequest req, User offerer) {
        BarterListing l = listingRepo.findById(listingId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Listing not found."));
        if (l.getStatus() != BarterListingStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT,
                "This listing is not open for offers (status: " + l.getStatus() + ").");
        }
        if (l.getOwner().getId().equals(offerer.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot offer on your own listing.");
        }
        if (offerRepo.findByListing_IdAndOfferer_Id(l.getId(), offerer.getId()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "You already have an offer on this listing.");
        }

        BarterOffer o = new BarterOffer();
        o.setListing(l);
        o.setOfferer(offerer);
        o.setOfferTitle(req.offerTitle().trim());
        o.setOfferCategory(req.offerCategory());
        o.setOfferDescription(req.offerDescription().trim());
        o.setStatus(BarterOfferStatus.PENDING);
        BarterOffer saved = offerRepo.save(o);

        notifications.notify(
            l.getOwner(),
            NotificationType.BARTER_OFFER_SUBMITTED,
            "New trade offer for \"" + l.getTitle() + "\"",
            offerer.getName() + " offered \"" + saved.getOfferTitle() + "\".",
            "/barter/" + l.getId()
        );

        return BarterOfferResponse.from(saved, false, true);
    }

    @Transactional
    public BarterOfferResponse uploadOfferPhotos(Long offerId, List<MultipartFile> files, User offerer) {
        BarterOffer o = offerRepo.findById(offerId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Offer not found."));
        if (!o.getOfferer().getId().equals(offerer.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the offerer can add photos.");
        }
        if (o.getStatus() != BarterOfferStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "Cannot edit a responded offer.");
        }
        if (files == null || files.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No files uploaded.");
        }
        if (o.getPhotos().size() + files.size() > MAX_PHOTOS) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "An offer can have at most " + MAX_PHOTOS + " photos.");
        }
        for (MultipartFile f : files) {
            o.getPhotos().add(storage.saveBarterOfferPhoto(o.getId(), f));
        }
        return BarterOfferResponse.from(o, false, true);
    }

    @Transactional(readOnly = true)
    public List<BarterOfferSummary> incoming(User owner) {
        return offerRepo.findByListing_Owner_IdOrderByCreatedAtDesc(owner.getId())
            .stream().map(BarterOfferSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public List<BarterOfferSummary> outgoing(User offerer) {
        return offerRepo.findByOfferer_IdOrderByCreatedAtDesc(offerer.getId())
            .stream().map(BarterOfferSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public BarterOfferResponse get(Long offerId, User viewer) {
        BarterOffer o = offerRepo.findById(offerId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Offer not found."));
        boolean isOwner = o.getListing().getOwner().getId().equals(viewer.getId());
        boolean isOfferer = o.getOfferer().getId().equals(viewer.getId());
        if (!isOwner && !isOfferer) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You don't have access to this offer.");
        }
        return BarterOfferResponse.from(o, isOwner, isOfferer);
    }

    @Transactional
    public BarterOfferResponse accept(Long offerId, User owner) {
        BarterOffer o = mustBeOwner(offerId, owner);
        if (o.getStatus() != BarterOfferStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Offer is already " + o.getStatus().name().toLowerCase() + ".");
        }
        // UC-12: trade offers must include at least one photo. Frontend enforces it
        // at submit time; this is the server-side belt-and-suspenders guard so
        // photoless offers (e.g. from a hand-rolled API call) can't be accepted.
        if (o.getPhotos() == null || o.getPhotos().isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT,
                "This offer has no photos and can't be accepted. Reject it instead.");
        }
        BarterListing l = o.getListing();
        if (l.getStatus() != BarterListingStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "Listing is not open for offers.");
        }

        Instant now = Instant.now();
        for (BarterOffer other : offerRepo.findByListing_IdAndStatus(l.getId(), BarterOfferStatus.PENDING)) {
            if (!other.getId().equals(o.getId())) {
                other.setStatus(BarterOfferStatus.REJECTED);
                other.setRejectionReason(BarterRejectReason.ANOTHER_OFFER_ACCEPTED);
                other.setRespondedAt(now);
                notifications.notify(
                    other.getOfferer(),
                    NotificationType.BARTER_OFFER_AUTO_REJECTED,
                    "Trade closed: \"" + l.getTitle() + "\"",
                    "Another offer was accepted before yours could be selected.",
                    "/me/barter"
                );
            }
        }

        o.setStatus(BarterOfferStatus.ACCEPTED);
        o.setRespondedAt(now);
        l.setStatus(BarterListingStatus.AGREED);

        notifications.notify(
            o.getOfferer(),
            NotificationType.BARTER_OFFER_ACCEPTED,
            "Your offer on \"" + l.getTitle() + "\" was accepted",
            "Contact details have been shared. Arrange the trade and confirm completion.",
            "/barter/" + l.getId()
        );

        return BarterOfferResponse.from(o, true, false);
    }

    @Transactional
    public BarterOfferResponse reject(Long offerId, BarterRejectReason reason, User owner) {
        BarterOffer o = mustBeOwner(offerId, owner);
        if (o.getStatus() != BarterOfferStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Offer is already " + o.getStatus().name().toLowerCase() + ".");
        }
        o.setStatus(BarterOfferStatus.REJECTED);
        o.setRejectionReason(reason);
        o.setRespondedAt(Instant.now());

        notifications.notify(
            o.getOfferer(),
            NotificationType.BARTER_OFFER_REJECTED,
            "Your offer on \"" + o.getListing().getTitle() + "\" was rejected",
            "Reason: " + prettify(reason.name()) + ".",
            "/barter/" + o.getListing().getId()
        );

        return BarterOfferResponse.from(o, true, false);
    }

    @Transactional
    public BarterOfferResponse withdraw(Long offerId, User offerer) {
        BarterOffer o = offerRepo.findById(offerId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Offer not found."));
        if (!o.getOfferer().getId().equals(offerer.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the offerer can withdraw this offer.");
        }
        if (o.getStatus() != BarterOfferStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT,
                "Offer is already " + o.getStatus().name().toLowerCase() + ".");
        }
        o.setStatus(BarterOfferStatus.WITHDRAWN);
        o.setRespondedAt(Instant.now());
        return BarterOfferResponse.from(o, false, true);
    }

    /** UC-14: each side independently confirms the trade was carried out. When both confirm, listing → COMPLETED. */
    @Transactional
    public BarterOfferResponse confirmCompletion(Long offerId, User user) {
        BarterOffer o = offerRepo.findById(offerId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Offer not found."));
        BarterListing l = o.getListing();
        boolean isOwner = l.getOwner().getId().equals(user.getId());
        boolean isOfferer = o.getOfferer().getId().equals(user.getId());
        if (!isOwner && !isOfferer) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You're not a party to this trade.");
        }
        if (o.getStatus() != BarterOfferStatus.ACCEPTED) {
            throw new ApiException(HttpStatus.CONFLICT, "Only an accepted offer can be confirmed.");
        }
        if (l.getStatus() == BarterListingStatus.COMPLETED) {
            return BarterOfferResponse.from(o, isOwner, isOfferer);
        }

        Instant now = Instant.now();
        if (isOwner && o.getOwnerConfirmedAt() == null) o.setOwnerConfirmedAt(now);
        if (isOfferer && o.getOffererConfirmedAt() == null) o.setOffererConfirmedAt(now);

        if (o.getOwnerConfirmedAt() != null && o.getOffererConfirmedAt() != null) {
            l.setStatus(BarterListingStatus.COMPLETED);
            // N5: notify BOTH parties so the second confirmer (the actor) also gets a record
            // in their bell — otherwise only the first confirmer learns about completion.
            User other = isOwner ? o.getOfferer() : l.getOwner();
            notifications.notify(
                other,
                NotificationType.BARTER_TRADE_COMPLETED,
                "Trade completed: \"" + l.getTitle() + "\"",
                "Both parties confirmed the exchange.",
                "/barter/" + l.getId()
            );
            notifications.notify(
                user,
                NotificationType.BARTER_TRADE_COMPLETED,
                "Trade completed: \"" + l.getTitle() + "\"",
                "You and " + other.getName() + " both confirmed — the exchange is done.",
                "/barter/" + l.getId()
            );
        }

        return BarterOfferResponse.from(o, isOwner, isOfferer);
    }

    // ========== helpers ==========

    /** Convert ENUM_LIKE_THIS into "Enum Like This" for user-facing notification text. */
    private static String prettify(String enumName) {
        if (enumName == null || enumName.isEmpty()) return "";
        String[] parts = enumName.toLowerCase().split("_");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].isEmpty()) continue;
            if (i > 0) sb.append(' ');
            sb.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
        }
        return sb.toString();
    }

    private BarterListing mustOwnListing(Long id, User owner) {
        BarterListing l = listingRepo.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Listing not found."));
        if (!l.getOwner().getId().equals(owner.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only modify your own listings.");
        }
        return l;
    }

    private BarterOffer mustBeOwner(Long offerId, User owner) {
        BarterOffer o = offerRepo.findById(offerId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Offer not found."));
        if (!o.getListing().getOwner().getId().equals(owner.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the listing owner can respond to this offer.");
        }
        return o;
    }

    private String normalizePhone(ContactPreference pref, String raw) {
        boolean needed = pref == ContactPreference.PHONE || pref == ContactPreference.BOTH;
        String phone = raw == null ? null : raw.trim();
        if (!needed) return null;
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
}
