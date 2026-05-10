package com.lostfound.auction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * NFR-11: persistent record of every payment status update.
 *
 * <p>One row per state transition (PENDING → COMPLETED, COMPLETED → REFUNDED, etc.)
 * so admins / post-mortems can reconstruct the lifecycle of any payment.
 */
@Entity
@Table(name = "payment_audit_log", indexes = {
    @Index(name = "ix_payaudit_payment", columnList = "payment_id"),
    @Index(name = "ix_payaudit_auction", columnList = "auction_id"),
    @Index(name = "ix_payaudit_created", columnList = "created_at")
})
public class PaymentAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "payment_id")
    private Long paymentId;

    @Column(name = "auction_id")
    private Long auctionId;

    @Column(name = "from_status", length = 30)
    private String fromStatus;

    @Column(name = "to_status", length = 30, nullable = false)
    private String toStatus;

    @Column(name = "amount_pkr", precision = 12, scale = 2)
    private BigDecimal amountPkr;

    @Column(name = "stripe_intent_id", length = 120)
    private String stripeIntentId;

    @Column(length = 200)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() { createdAt = Instant.now(); }

    public Long getId() { return id; }
    public Long getPaymentId() { return paymentId; }
    public void setPaymentId(Long paymentId) { this.paymentId = paymentId; }
    public Long getAuctionId() { return auctionId; }
    public void setAuctionId(Long auctionId) { this.auctionId = auctionId; }
    public String getFromStatus() { return fromStatus; }
    public void setFromStatus(String fromStatus) { this.fromStatus = fromStatus; }
    public String getToStatus() { return toStatus; }
    public void setToStatus(String toStatus) { this.toStatus = toStatus; }
    public BigDecimal getAmountPkr() { return amountPkr; }
    public void setAmountPkr(BigDecimal amountPkr) { this.amountPkr = amountPkr; }
    public String getStripeIntentId() { return stripeIntentId; }
    public void setStripeIntentId(String stripeIntentId) { this.stripeIntentId = stripeIntentId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Instant getCreatedAt() { return createdAt; }
}
