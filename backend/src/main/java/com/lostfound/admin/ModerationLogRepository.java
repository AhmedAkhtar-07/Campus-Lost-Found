package com.lostfound.admin;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ModerationLogRepository extends JpaRepository<ModerationLog, Long> {

    List<ModerationLog> findByKindAndTargetIdOrderByCreatedAtDesc(
        ModerationActionKind kind, Long targetId
    );

    Optional<ModerationLog> findFirstByKindAndTargetIdOrderByCreatedAtDesc(
        ModerationActionKind kind, Long targetId
    );

    Page<ModerationLog> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
