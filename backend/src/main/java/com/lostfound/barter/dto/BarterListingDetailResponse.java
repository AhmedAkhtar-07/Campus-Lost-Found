package com.lostfound.barter.dto;

import com.lostfound.barter.BarterListing;
import com.lostfound.barter.BarterOffer;
import com.lostfound.barter.BarterOfferStatus;
import com.lostfound.barter.BarterRejectReason;
import com.lostfound.lostfound.ItemCategory;

import java.time.Instant;
import java.util.List;

public record BarterListingDetailResponse(
    BarterListingResponse listing,
    /** Offers on this listing (owner only). */
    List<IncomingOffer> incomingOffers,
    /** When listing.status = AGREED, this is the accepted offer summary, with both confirmation timestamps. */
    AcceptedOfferSnapshot acceptedOffer
) {
    public record IncomingOffer(
        Long id,
        String offererName,
        String offerTitle,
        ItemCategory offerCategory,
        String offerDescription,
        List<String> offerPhotoUrls,
        BarterOfferStatus status,
        Instant createdAt,
        BarterRejectReason rejectionReason
    ) {
        public static IncomingOffer from(BarterOffer o) {
            List<String> urls = o.getPhotos().stream()
                .map(fn -> "/api/uploads/barter-offers/" + o.getId() + "/" + fn)
                .toList();
            return new IncomingOffer(
                o.getId(),
                o.getOfferer().getName(),
                o.getOfferTitle(),
                o.getOfferCategory(),
                o.getOfferDescription(),
                urls,
                o.getStatus(),
                o.getCreatedAt(),
                o.getRejectionReason()
            );
        }
    }

    public record AcceptedOfferSnapshot(
        Long offerId,
        String offererName,
        String offererEmail,
        String ownerEmail,
        String ownerPhone,
        Instant ownerConfirmedAt,
        Instant offererConfirmedAt
    ) {
        public static AcceptedOfferSnapshot from(BarterOffer o, BarterListing l) {
            return new AcceptedOfferSnapshot(
                o.getId(),
                o.getOfferer().getName(),
                o.getOfferer().getEmail(),
                l.getOwner().getEmail(),
                l.getContactPhone(),
                o.getOwnerConfirmedAt(),
                o.getOffererConfirmedAt()
            );
        }
    }

    public static BarterListingDetailResponse of(
        BarterListing l, BarterOfferStatus viewerOffer, boolean isOwner,
        List<IncomingOffer> offers, AcceptedOfferSnapshot accepted
    ) {
        return new BarterListingDetailResponse(
            BarterListingResponse.from(l, isOwner, viewerOffer),
            offers,
            accepted
        );
    }
}
