package com.lostfound.activity;

public enum ActivityKind {
    REPORT_POSTED,      // You posted a LOST/FOUND
    REPORT_RESOLVED,    // Your report was marked RETURNED/CANCELLED/EXPIRED/TRADED
    CLAIM_SUBMITTED,    // You submitted a claim
    CLAIM_ANSWERED,     // Your claim was accepted or rejected by the finder
    CLAIM_RECEIVED,     // Someone claimed your FOUND item
    CLAIM_RESPONDED,    // You accepted or rejected a claim
    OFFER_SUBMITTED,    // You submitted a barter offer
    OFFER_ANSWERED,     // Your offer was accepted or rejected
    OFFER_RECEIVED,     // Someone offered to trade on your barter listing
    OFFER_RESPONDED,    // You accepted or rejected a barter offer
    AUCTION_STARTED,    // You started an auction
    AUCTION_BID_PLACED, // You placed a bid
    AUCTION_RESOLVED    // Your auction ended / paid / completed
}
