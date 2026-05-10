package com.lostfound.auction;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * NFR-11: write one row per payment-status change.
 *
 * <p>Writes are best-effort — failures are swallowed so a logging hiccup never
 * aborts the underlying payment flow.
 */
@Service
public class PaymentAuditService {

    private static final Logger log = LoggerFactory.getLogger(PaymentAuditService.class);

    private final PaymentAuditLogRepository repo;

    public PaymentAuditService(PaymentAuditLogRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public void record(Payment p, PaymentStatus from, PaymentStatus to, String reason) {
        try {
            PaymentAuditLog row = new PaymentAuditLog();
            row.setPaymentId(p == null ? null : p.getId());
            row.setAuctionId(p == null || p.getAuction() == null ? null : p.getAuction().getId());
            row.setFromStatus(from == null ? null : from.name());
            row.setToStatus(to == null ? "UNKNOWN" : to.name());
            row.setAmountPkr(p == null ? null : p.getAmountPkr());
            row.setStripeIntentId(p == null ? null : p.getStripePaymentIntentId());
            row.setReason(reason);
            repo.save(row);
        } catch (Exception e) {
            log.error("[payment-audit] failed to record {} → {} for payment {}: {}",
                from, to, p == null ? "?" : p.getId(), e.getMessage());
        }
    }
}
