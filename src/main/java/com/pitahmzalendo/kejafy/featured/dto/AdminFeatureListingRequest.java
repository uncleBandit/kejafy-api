package com.pitahmzalendo.kejafy.featured.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Free, admin-granted featured time, added on top of any time already left. */
public record AdminFeatureListingRequest(
        @NotNull(message = "days is required")
        @Min(1) @Max(365)
        Integer days
) {
}
