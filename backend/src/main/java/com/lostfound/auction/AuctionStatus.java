package com.lostfound.auction;

public enum AuctionStatus {
    LIVE,        // accepting bids until endsAt
    ENDED,       // endsAt passed; winner declared (or no bids)
    PAID,        // winner paid via Stripe; awaiting handover confirmations
    COMPLETED,   // both finder + winner confirmed handover
    CANCELLED    // finder cancelled before payment
}
