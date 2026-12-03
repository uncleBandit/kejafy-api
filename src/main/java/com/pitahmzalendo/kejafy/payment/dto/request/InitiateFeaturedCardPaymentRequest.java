package com.pitahmzalendo.kejafy.payment.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** package is a code from GET /api/v1/featured/packages, e.g. "FEATURED_7D". */
public record InitiateFeaturedCardPaymentRequest(
        @NotNull(message = "listingId is required")
        Long listingId,

        @NotBlank(message = "featuredPackage is required")
        String featuredPackage
) {
}
