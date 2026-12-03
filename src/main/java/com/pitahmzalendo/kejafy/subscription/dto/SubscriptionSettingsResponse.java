package com.pitahmzalendo.kejafy.subscription.dto;

import com.pitahmzalendo.kejafy.subscription.entity.SubscriptionSettings;

import java.time.Instant;

public record SubscriptionSettingsResponse(
        boolean freePeriodActive,
        Instant freePeriodEndsAt,
        Integer freePeriodListingLimit,
        int freeListingLimit,
        String currency,
        Instant updatedAt
) {
    public static SubscriptionSettingsResponse from(SubscriptionSettings settings, String currency) {
        return new SubscriptionSettingsResponse(
                settings.isFreePeriodActive(Instant.now()),
                settings.getFreePeriodEndsAt(),
                settings.getFreePeriodListingLimit(),
                settings.getFreeListingLimit(),
                currency,
                settings.getUpdatedAt()
        );
    }
}
