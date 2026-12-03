package com.pitahmzalendo.kejafy.preference.dto;

import com.pitahmzalendo.kejafy.listing.entity.PropertyType;
import com.pitahmzalendo.kejafy.preference.entity.HomeIntent;
import com.pitahmzalendo.kejafy.preference.entity.HomePreferences;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;

/**
 * saved=false (and every field empty) when the user hasn't set any yet,
 * so the app can tell "never asked" from "no preference".
 */
public record HomePreferencesResponse(
        boolean saved,
        HomeIntent intent,
        String neighbourhood,
        Set<PropertyType> propertyTypes,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        Integer minBedrooms,
        boolean notificationsEnabled,
        Instant updatedAt
) {
    public static HomePreferencesResponse empty() {
        return new HomePreferencesResponse(false, null, null, Set.of(), null, null, null, false, null);
    }

    public static HomePreferencesResponse from(HomePreferences p) {
        return new HomePreferencesResponse(true, p.getIntent(), p.getNeighbourhood(), Set.copyOf(p.getPropertyTypes()),
                p.getMinPrice(), p.getMaxPrice(), p.getMinBedrooms(), p.isNotificationsEnabled(), p.getUpdatedAt());
    }
}
