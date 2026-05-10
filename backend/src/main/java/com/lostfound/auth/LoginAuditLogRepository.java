package com.lostfound.auth;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoginAuditLogRepository extends JpaRepository<LoginAuditLog, Long> {
    Page<LoginAuditLog> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
