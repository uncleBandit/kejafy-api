package com.pitahmzalendo.kejafy.standing.dto;

import com.pitahmzalendo.kejafy.user.entity.SellerStanding;

import java.util.List;

/**
 * A seller's standing and what it currently blocks. strikes includes
 * expired and lifted ones (active=false) so the seller sees their record.
 * strikesUntilRestricted / strikesUntilSuspended are 0 once reached.
 */
public record SellerStandingResponse(
        Long sellerId,
        SellerStanding standing,
        long activeStrikes,
        int strikesUntilRestricted,
        int strikesUntilSuspended,
        boolean canSubmitListings,
        boolean canFeatureListings,
        boolean listingsVisible,
        List<StrikeResponse> strikes
) {
}
