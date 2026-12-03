package com.pitahmzalendo.kejafy.subscription.dto;

import java.time.Instant;
import java.util.List;

/**
 * A seller's current plan, how much of their listing allowance they're
 * using, and what every plan costs, so the app can render the plan picker
 * and a "you've reached your limit" prompt from one call.
 *
 * freePeriodActive=true: the launch free period is running, every seller
 * gets the same free-period cap (listingLimit) and canBuyPlans=false;
 * show freePeriodEndsAt as "free until ...".
 *
 * active=false with plan=null means the seller is on the free tier.
 * listingLimit null always means unlimited.
 */
public record MembershipResponse(
        boolean freePeriodActive,
        Instant freePeriodEndsAt,
        boolean active,
        String plan,
        String planName,
        Instant expiresAt,
        Integer listingLimit,
        long activeListings,
        int freeListingLimit,
        boolean canBuyPlans,
        List<SellerPlanResponse> plans
) {
}
