package com.pitahmzalendo.kejafy.standing.dto;

import com.pitahmzalendo.kejafy.standing.entity.SellerStrike;
import com.pitahmzalendo.kejafy.standing.entity.StrikeReason;

import java.time.Instant;

public record StrikeResponse(
        Long id,
        StrikeReason reason,
        Long listingId,
        Long reportId,
        String notes,
        boolean active,
        Instant createdAt,
        Instant expiresAt,
        Instant liftedAt,
        String liftReason
) {
    public static StrikeResponse from(SellerStrike strike) {
        return new StrikeResponse(strike.getId(), strike.getReason(), strike.getListingId(), strike.getReportId(),
                strike.getNotes(), strike.isActive(Instant.now()), strike.getCreatedAt(), strike.getExpiresAt(),
                strike.getLiftedAt(), strike.getLiftReason());
    }
}
