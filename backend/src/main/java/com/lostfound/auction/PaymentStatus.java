package com.lostfound.auction;

public enum PaymentStatus {
    PENDING,    // PaymentIntent created, waiting on confirmation
    COMPLETED,  // Stripe confirmed (re-verified server-side)
    FAILED      // Card declined or other failure
}
