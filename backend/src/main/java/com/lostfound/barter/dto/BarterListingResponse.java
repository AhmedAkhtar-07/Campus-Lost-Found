package com.lostfound.barter.dto;

import com.lostfound.barter.BarterListing;
import com.lostfound.barter.BarterListingStatus;
import com.lostfound.barter.BarterOfferStatus;
import com.lostfound.lostfound.ContactPreference;
import com.lostfound.lostfound.ItemCategory;

import java.time.Instant;
import java.util.List;

public record BarterListingResponse(
    Long id,
    String ownerName,
    Long ownerId,
    String title,
    ItemCategory category,
    String description,
    String location,
    String itemCondition,
    ItemCategory wantsCategory,
    String wantsDescription,
    ContactPreference contactPreference,
    BarterListingStatus status,
    List<String> photoUrls,
    Instant createdAt,
    Instant updatedAt,
    boolean isOwner,
    /** Null if viewer has no offer; else PENDING/ACCEPTED/REJECTED/WITHDRAWN. */
    BarterOfferStatus viewerOfferStatus,
    String contactEmail,
    String contactPhone
) {
    public static BarterListingResponse from(BarterListing l, boolean isOwner, BarterOfferStatus viewerOffer) {
        List<String> urls = l.getPhotos().stream()
            .map(fn -> "/api/uploads/barter-listings/" + l.getId() + "/" + fn)
            .toList();
        return new BarterListingResponse(
            l.getId(),
            l.getOwner().getName(),
            l.getOwner().getId(),
            l.getTitle(),
            l.getCategory(),
            l.getDescription(),
            l.getLocation(),
            l.getItemCondition(),
            l.getWantsCategory(),
            l.getWantsDescription(),
            l.getContactPreference(),
            l.getStatus(),
            urls,
            l.getCreatedAt(),
            l.getUpdatedAt(),
            isOwner,
            viewerOffer,
            (isOwner && (l.getContactPreference() == ContactPreference.EMAIL || l.getContactPreference() == ContactPreference.BOTH))
                ? l.getOwner().getEmail() : null,
            (isOwner && (l.getContactPreference() == ContactPreference.PHONE || l.getContactPreference() == ContactPreference.BOTH))
                ? l.getContactPhone() : null
        );
    }
}
