package com.pitahmzalendo.kejafy.preference.dto;

import com.pitahmzalendo.kejafy.listing.entity.PropertyType;
import com.pitahmzalendo.kejafy.preference.entity.HomeIntent;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.Set;

/**
 * PUT /api/v1/users/me/preferences: the whole set, every field optional.
 * A null or omitted field means "no preference" (it clears what was saved).
 */
public record UpdateHomePreferencesRequest(
        HomeIntent intent,
        @Size(max = 120, message = "neighbourhood is too long")
        String neighbourhood,
        @Size(max = 9, message = "Too many property types")
        Set<PropertyType> propertyTypes,
        @Positive(message = "minPrice must be positive")
        BigDecimal minPrice,
        @Positive(message = "maxPrice must be positive")
        BigDecimal maxPrice,
        @Min(value = 0, message = "minBedrooms must be 0 (studio) or more")
        @Max(value = 20, message = "minBedrooms must be 20 or fewer")
        Integer minBedrooms,
        Boolean notificationsEnabled
) {
    @AssertTrue(message = "minPrice must not be more than maxPrice")
    public boolean isPriceRangeValid() {
        return minPrice == null || maxPrice == null || minPrice.compareTo(maxPrice) <= 0;
    }
}
