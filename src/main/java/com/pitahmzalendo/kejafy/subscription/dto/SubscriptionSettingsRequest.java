package com.pitahmzalendo.kejafy.subscription.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/**
 * Replaces the platform billing settings.
 *
 * freePeriodEndsAt: when the launch free period ends (ISO-8601, e.g.
 * "2027-06-03T00:00:00Z"). Null or a past time ends it now, so
 * subscriptions are enforced immediately; a later time extends it.
 *
 * freePeriodListingLimit: per-seller cap on active listings during the
 * free period. Required unless freePeriodUnlimited=true.
 */
public record SubscriptionSettingsRequest(
        Instant freePeriodEndsAt,

        @Min(value = 1, message = "freePeriodListingLimit must be at least 1")
        @Max(1000)
        Integer freePeriodListingLimit,

        Boolean freePeriodUnlimited,

        @NotNull(message = "freeListingLimit is required")
        @Min(0) @Max(1000)
        Integer freeListingLimit
) {
}
