package com.lostfound.auction.dto;

import com.lostfound.auction.Auction;
import com.lostfound.auction.AuctionStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record AuctionSummary(
    Long id,
    Long reportId,
    String reportTitle,
    String finderName,
    BigDecimal startingPrice,
    BigDecimal minimumBidIncrement,
    BigDecimal currentBid,
    BigDecimal finalPrice,
    String currentBidderName,
    String winnerName,
    Instant startsAt,
    Instant endsAt,
    Instant paymentDeadline,
    AuctionStatus status,
    String thumbnailUrl
) {
    public static AuctionSummary from(Auction a) {
        List<String> photos = a.getFoundReport().getPhotos();
        String thumb = photos.isEmpty() ? null
            : "/api/uploads/reports/" + a.getFoundReport().getId() + "/" + photos.get(0);
        return new AuctionSummary(
            a.getId(),
            a.getFoundReport().getId(),
            a.getFoundReport().getTitle(),
            a.getFinder().getName(),
            a.getStartingPrice(),
            a.getMinimumBidIncrement(),
            a.getCurrentBid(),
            a.getFinalPrice(),
            a.getCurrentBidder() == null ? null : a.getCurrentBidder().getName(),
            a.getWinner() == null ? null : a.getWinner().getName(),
            a.getStartsAt(),
            a.getEndsAt(),
            a.getPaymentDeadline(),
            a.getStatus(),
            thumb
        );
    }
}
