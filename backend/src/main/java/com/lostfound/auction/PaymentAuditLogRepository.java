package com.lostfound.auction;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentAuditLogRepository extends JpaRepository<PaymentAuditLog, Long> {
    Page<PaymentAuditLog> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
