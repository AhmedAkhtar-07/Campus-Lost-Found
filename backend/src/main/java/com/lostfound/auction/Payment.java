package com.lostfound.auction;

import com.lostfound.auth.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "auction_id", nullable = false, unique = true)
    private Auction auction;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payer_id", nullable = false)
    private User payer;

    /** Amount as quoted in PKR. */
    @Column(name = "amount_pkr", nullable = false, precision = 12, scale = 2)
    private BigDecimal amountPkr;

    /** Amount actually charged via Stripe (USD test mode equivalent). */
    @Column(name = "amount_usd", nullable = false, precision = 12, scale = 2)
    private BigDecimal amountUsd;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethod method = PaymentMethod.CARD;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status = PaymentStatus.PENDING;

    /** Stripe-issued PaymentIntent id (pi_...). */
    @Column(name = "stripe_payment_intent_id", length = 100)
    private String stripePaymentIntentId;

    /** Stripe-issued charge id (ch_...). Filled after successful confirmation. */
    @Column(name = "stripe_charge_id", length = 100)
    private String stripeChargeId;

    /** Our user-facing reference number. */
    @Column(name = "transaction_ref", length = 40, nullable = false)
    private String transactionRef;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @PrePersist
    void onCreate() { createdAt = Instant.now(); }

    public Long getId() { return id; }
    public Auction getAuction() { return auction; }
    public void setAuction(Auction auction) { this.auction = auction; }
    public User getPayer() { return payer; }
    public void setPayer(User payer) { this.payer = payer; }
    public BigDecimal getAmountPkr() { return amountPkr; }
    public void setAmountPkr(BigDecimal amountPkr) { this.amountPkr = amountPkr; }
    public BigDecimal getAmountUsd() { return amountUsd; }
    public void setAmountUsd(BigDecimal amountUsd) { this.amountUsd = amountUsd; }
    public PaymentMethod getMethod() { return method; }
    public void setMethod(PaymentMethod method) { this.method = method; }
    public PaymentStatus getStatus() { return status; }
    public void setStatus(PaymentStatus status) { this.status = status; }
    public String getStripePaymentIntentId() { return stripePaymentIntentId; }
    public void setStripePaymentIntentId(String s) { this.stripePaymentIntentId = s; }
    public String getStripeChargeId() { return stripeChargeId; }
    public void setStripeChargeId(String s) { this.stripeChargeId = s; }
    public String getTransactionRef() { return transactionRef; }
    public void setTransactionRef(String t) { this.transactionRef = t; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant t) { this.completedAt = t; }
}
