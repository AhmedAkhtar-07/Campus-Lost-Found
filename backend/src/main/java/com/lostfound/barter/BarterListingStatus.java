package com.lostfound.barter;

public enum BarterListingStatus {
    ACTIVE,     // open for offers
    AGREED,     // an offer was accepted; both parties need to confirm the handover
    COMPLETED,  // both parties confirmed the trade was carried out
    CANCELLED   // owner cancelled before a trade completed
}
