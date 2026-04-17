package com.lostfound.barter.dto;

import com.lostfound.barter.BarterOffer;
import com.lostfound.barter.BarterOfferStatus;
import com.lostfound.barter.BarterRejectReason;
import com.lostfound.lostfound.ItemCategory;

import java.time.Instant;
import java.util.List;

public record BarterOfferResponse(
    Long id,
    Long listingId,
    String listingTitle,
    String offererName,
    String offerTitle,
    ItemCategory offerCategory,
    String offerDescription,
    List<String> offerPhotoUrls,
    BarterOfferStatus status,
    BarterRejectReason rejectionReason,
    Instant createdAt,
    Instant respondedAt,
    Instant ownerConfirmedAt,
    Instant offererConfirmedAt,
    boolean isOwner,
    boolean isOfferer,
    ContactExchange contacts
) {
    public record ContactExchange(
        String offererEmail,
        String ownerEmail,
        String ownerPhone
    ) {}

    public static BarterOfferResponse from(BarterOffer o, boolean isOwner, boolean isOfferer) {
        List<String> urls = o.getPhotos().stream()
            .map(fn -> "/api/uploads/barter-offers/" + o.getId() + "/" + fn)
            .toList();

        ContactExchange contacts = null;
        if (o.getStatus() == BarterOfferStatus.ACCEPTED) {
            contacts = new ContactExchange(
                o.getOfferer().getEmail(),
                o.getListing().getOwner().getEmail(),
                o.getListing().getContactPhone()
            );
        }

        return new BarterOfferResponse(
            o.getId(),
            o.getListing().getId(),
            o.getListing().getTitle(),
            o.getOfferer().getName(),
            o.getOfferTitle(),
            o.getOfferCategory(),
            o.getOfferDescription(),
            urls,
            o.getStatus(),
            o.getRejectionReason(),
            o.getCreatedAt(),
            o.getRespondedAt(),
            o.getOwnerConfirmedAt(),
            o.getOffererConfirmedAt(),
            isOwner,
            isOfferer,
            contacts
        );
    }
}
