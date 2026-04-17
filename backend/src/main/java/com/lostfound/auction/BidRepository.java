package com.lostfound.auction;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BidRepository extends JpaRepository<Bid, Long> {

    List<Bid> findByAuction_IdOrderByPlacedAtDesc(Long auctionId);

    List<Bid> findByBidder_IdOrderByPlacedAtDesc(Long bidderId);
}
