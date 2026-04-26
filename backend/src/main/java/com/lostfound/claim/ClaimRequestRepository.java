package com.lostfound.claim;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ClaimRequestRepository extends JpaRepository<ClaimRequest, Long> {

    boolean existsByFoundReport_IdAndClaimant_IdAndStatusIn(
        Long foundReportId, Long claimantId, List<ClaimStatus> statuses
    );

    List<ClaimRequest> findByFoundReport_Owner_IdOrderByCreatedAtDesc(Long ownerId);

    List<ClaimRequest> findByFoundReport_Owner_IdAndStatusNotOrderByCreatedAtDesc(
        Long ownerId, ClaimStatus excludedStatus
    );

    List<ClaimRequest> findByClaimant_IdOrderByCreatedAtDesc(Long claimantId);

    List<ClaimRequest> findByFoundReport_IdAndStatus(Long foundReportId, ClaimStatus status);

    Optional<ClaimRequest> findByFoundReport_IdAndClaimant_IdAndStatus(
        Long foundReportId, Long claimantId, ClaimStatus status
    );

    Optional<ClaimRequest> findByFoundReport_IdAndClaimant_Id(
        Long foundReportId, Long claimantId
    );

    void deleteByFoundReport_Id(Long foundReportId);
}
