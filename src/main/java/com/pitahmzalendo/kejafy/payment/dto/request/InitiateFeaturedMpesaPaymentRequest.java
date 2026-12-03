package com.pitahmzalendo.kejafy.payment.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** package is a code from GET /api/v1/featured/packages, e.g. "FEATURED_7D". */
public record InitiateFeaturedMpesaPaymentRequest(
        @NotNull(message = "listingId is required")
        Long listingId,

        @NotBlank(message = "featuredPackage is required")
        String featuredPackage,

        @NotBlank(message = "phoneNumber is required")
        @Pattern(
                regexp = "^(0[71][0-9]{8}|\\+?254[71][0-9]{8})$",
                message = "phoneNumber must be a valid Safaricom number, e.g. 0712345678"
        )
        String phoneNumber
) {
}
