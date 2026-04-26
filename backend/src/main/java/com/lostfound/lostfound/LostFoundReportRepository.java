package com.lostfound.lostfound;

import com.lostfound.auth.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface LostFoundReportRepository
        extends JpaRepository<LostFoundReport, Long>, JpaSpecificationExecutor<LostFoundReport> {

    Page<LostFoundReport> findByOwnerOrderByCreatedAtDesc(User owner, Pageable pageable);

    List<LostFoundReport> findByOwner_IdOrderByCreatedAtDesc(Long ownerId);

    List<LostFoundReport> findTop20ByTypeAndCategoryAndStatusAndIdNotAndOwnerIdNot(
        ReportType type, ItemCategory category, ReportStatus status, Long excludeId, Long excludeOwnerId
    );

    boolean existsByOwner_IdAndRespondsToReportId(Long ownerId, Long respondsToReportId);

    boolean existsByOwner_IdAndRespondsToReportIdAndStatusNotIn(
        Long ownerId, Long respondsToReportId, List<ReportStatus> excludedStatuses
    );

    List<LostFoundReport> findByRespondsToReportIdAndStatusOrderByCreatedAtDesc(
        Long respondsToReportId, ReportStatus status
    );
}
