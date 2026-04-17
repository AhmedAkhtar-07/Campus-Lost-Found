package com.lostfound.barter.dto;

import com.lostfound.barter.BarterListingStatus;
import com.lostfound.barter.BarterOffer;
import com.lostfound.barter.BarterOfferStatus;

import java.time.Instant;

public record BarterOfferSummary(
    Long id,
    Long listingId,
    String listingTitle,
    BarterListingStatus listingStatus,
    String offererName,
    String offerTitle,
    BarterOfferStatus status,
    Instant createdAt
) {
    public static BarterOfferSummary from(BarterOffer o) {
        return new BarterOfferSummary(
            o.getId(),
            o.getListing().getId(),
            o.getListing().getTitle(),
            o.getListing().getStatus(),
            o.getOfferer().getName(),
            o.getOfferTitle(),
            o.getStatus(),
            o.getCreatedAt()
        );
    }
}
