package com.pitahmzalendo.kejafy.user.entity;

/**
 * A seller's account standing, derived from their active strikes (see
 * StandingService for the thresholds). Stored on User so feed queries can
 * hide suspended sellers cheaply; StandingService is the only writer.
 *
 * GOOD       - no active strikes.
 * WARNING    - 1 strike. Nothing blocked; the seller is told why.
 * RESTRICTED - 2 strikes. No new submissions, no featuring, no plan purchases.
 * SUSPENDED  - 3+ strikes. All of the above, and their listings are hidden
 *              from the public feed until an admin lifts strikes or they expire.
 */
public enum SellerStanding {
    GOOD,
    WARNING,
    RESTRICTED,
    SUSPENDED;

    public boolean isRestricted() {
        return this == RESTRICTED || this == SUSPENDED;
    }
}
