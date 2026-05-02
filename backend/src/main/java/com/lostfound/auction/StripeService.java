package com.lostfound.auction;

import com.lostfound.common.ApiException;
import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.param.PaymentIntentCreateParams;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

@Service
public class StripeService {

    private static final Logger log = LoggerFactory.getLogger(StripeService.class);

    // Project-shared test-mode fallback. Used if the env / yml resolves to blank,
    // so a teammate with STRIPE_SECRET_KEY="" set anywhere (shell, .env, docker)
    // doesn't break payments — Stripe test mode is safe to ship.
    private static final String FALLBACK_SECRET_KEY =
        "sk_test_51TNTdYC2PVFrnBA08yG0983FXxV48xQ4junxuy1j4TTdIcaa5P71YTKk4XIB8ibhoun4TUbCpK2EHzSlnuQ8fpnW007D0eswwu";
    private static final String FALLBACK_PUBLISHABLE_KEY =
        "pk_test_51TNTdYC2PVFrnBA0GilHkvQBbFrK6AD220bmn9C0Ckqsjo3UAPQ6WznRsBoSFpAv06tY6VFoefr22ZEVTxWCtrgz00j7FX5Kib";

    private final String secretKey;
    private final BigDecimal pkrToUsdRate;
    private final String publishableKey;

    public StripeService(
        @Value("${app.stripe.secret-key:}") String secretKey,
        @Value("${app.stripe.publishable-key:}") String publishableKey,
        @Value("${app.stripe.pkr-to-usd-rate:280}") BigDecimal pkrToUsdRate
    ) {
        this.secretKey = (secretKey == null || secretKey.isBlank() || secretKey.contains("REPLACE_ME"))
            ? FALLBACK_SECRET_KEY : secretKey;
        this.publishableKey = (publishableKey == null || publishableKey.isBlank() || publishableKey.contains("REPLACE_ME"))
            ? FALLBACK_PUBLISHABLE_KEY : publishableKey;
        this.pkrToUsdRate = pkrToUsdRate;
    }

    @PostConstruct
    void init() {
        Stripe.apiKey = secretKey;
        if (secretKey.equals(FALLBACK_SECRET_KEY)) {
            log.info("Stripe: using project-shared test-mode key (env/yml was blank).");
        }
    }

    public String getPublishableKey() {
        return publishableKey;
    }

    /** Convert PKR to USD using the configured rate. Returns USD with 2 decimal places. */
    public BigDecimal convertPkrToUsd(BigDecimal pkr) {
        return pkr.divide(pkrToUsdRate, 2, RoundingMode.HALF_UP);
    }

    /**
     * Create a Stripe PaymentIntent for the given USD amount.
     * Returns the PaymentIntent (caller should store {@code id} and pass {@code clientSecret} to frontend).
     */
    public PaymentIntent createPaymentIntent(BigDecimal usdAmount, Long auctionId, Long payerId) {
        // Stripe rejects charges below $0.50 USD with amount_too_small. Floor the charge to the
        // minimum so small-PKR auctions still clear; the PKR owed is recorded separately on Payment.
        BigDecimal chargeUsd = usdAmount.max(new BigDecimal("0.50"));
        long cents = chargeUsd.multiply(BigDecimal.valueOf(100)).longValueExact();
        try {
            PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                .setAmount(cents)
                .setCurrency("usd")
                .addPaymentMethodType("card")
                .putMetadata("auctionId", String.valueOf(auctionId))
                .putMetadata("payerId", String.valueOf(payerId))
                .build();
            return PaymentIntent.create(params);
        } catch (StripeException e) {
            log.error("Stripe createPaymentIntent failed: {}", e.getMessage());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Payment provider error: " + e.getMessage());
        }
    }

    public PaymentIntent retrievePaymentIntent(String paymentIntentId) {
        try {
            return PaymentIntent.retrieve(paymentIntentId);
        } catch (StripeException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Could not retrieve payment: " + e.getMessage());
        }
    }

    /** Pull the charge id off a succeeded PaymentIntent. */
    public String chargeIdOf(PaymentIntent pi) {
        try {
            return pi.getLatestCharge();
        } catch (Throwable t) {
            return null;
        }
    }
}
