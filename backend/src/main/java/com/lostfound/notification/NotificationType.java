package com.lostfound.notification;

public enum NotificationType {
    CLAIM_SUBMITTED,       // → finder: someone claimed your FOUND item
    CLAIM_ACCEPTED,        // → claimant: your claim was accepted
    CLAIM_REJECTED,        // → claimant: your claim was rejected
    CLAIM_AUTO_REJECTED,   // → sibling claimants when another claim was accepted first
    CLAIM_WITHDRAWN,       // → finder: claimant withdrew a pending claim
    HANDOVER_FAILED,       // → finder: claimant marked the item as not received after acceptance
    DIRECT_RESPONSE,       // → lost-owner: someone posted a FOUND in response to your LOST
    REPORT_RETURNED,       // → other party once both sides confirm handover (terminal)
    HANDOVER_PENDING_CONFIRMATION,  // → other party when first side confirmed; waiting on the second
    REPORT_CANCELLED,      // → accepted claimant: owner cancelled the report
    REPORT_EXPIRED,        // → owner: their LOST report aged out and was auto-expired
    BARTER_OFFER_SUBMITTED,  // → finder: someone offered a trade on your IN_BARTER item
    BARTER_OFFER_ACCEPTED,   // → offerer: your offer was accepted
    BARTER_OFFER_REJECTED,   // → offerer: your offer was rejected
    BARTER_OFFER_AUTO_REJECTED, // → sibling offerers when another offer was accepted first
    BARTER_TRADE_COMPLETED,     // → the other party once both sides confirm the trade
    AUCTION_PUBLISHED,          // → finder when their auction goes live (UC-15 step 10)
    AUCTION_OUTBID,             // → previous high bidder
    AUCTION_NEW_BID,            // → auction owner on every new high bid
    AUCTION_FORFEITED,          // → previous winner who didn't pay in time
    AUCTION_WON,                // → winner when auction ends
    AUCTION_ENDED_FINDER,       // → finder when auction ends with a winner
    AUCTION_NO_BIDS,            // → finder when auction ends with no bids
    AUCTION_PAID,               // → finder when winner pays
    AUCTION_PAYMENT_CONFIRMED,  // → winner when their payment succeeds
    AUCTION_PAYMENT_FAILED,     // → winner when Stripe declines / fails
    AUCTION_COMPLETED,          // → other party once both confirm handover
    ADMIN_ACCOUNT_BLOCKED,      // → user: admin blocked the account
    ADMIN_ACCOUNT_UNBLOCKED,    // → user: admin restored the account
    ADMIN_CONTENT_REMOVED       // → owner: admin removed a post/listing/auction
}
