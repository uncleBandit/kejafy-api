package com.pitahmzalendo.kejafy.standing.service;

import com.pitahmzalendo.kejafy.standing.dto.SellerStandingResponse;
import com.pitahmzalendo.kejafy.standing.dto.StrikeResponse;
import com.pitahmzalendo.kejafy.user.entity.SellerStanding;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Builds the standing view shared by the seller and admin endpoints. */
@Component
public class StandingViews {

    private final StandingService standingService;

    public StandingViews(StandingService standingService) {
        this.standingService = standingService;
    }

    @Transactional(readOnly = true)
    public SellerStandingResponse forSeller(Long sellerId) {
        long active = standingService.activeStrikeCount(sellerId);
        SellerStanding standing = StandingService.standingFor(active);
        return new SellerStandingResponse(
                sellerId,
                standing,
                active,
                (int) Math.max(0, StandingService.RESTRICTED_AT - active),
                (int) Math.max(0, StandingService.SUSPENDED_AT - active),
                !standing.isRestricted(),
                !standing.isRestricted(),
                standing != SellerStanding.SUSPENDED,
                standingService.strikes(sellerId).stream().map(StrikeResponse::from).toList()
        );
    }
}
