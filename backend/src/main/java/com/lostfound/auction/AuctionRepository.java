package com.lostfound.auction;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface AuctionRepository extends JpaRepository<Auction, Long>, JpaSpecificationExecutor<Auction> {

    Optional<Auction> findByFoundReport_Id(Long foundReportId);

    Page<Auction> findByStatusOrderByEndsAtAsc(AuctionStatus status, Pageable pageable);

    List<Auction> findByFinder_IdOrderByStartsAtDesc(Long finderId);
}
