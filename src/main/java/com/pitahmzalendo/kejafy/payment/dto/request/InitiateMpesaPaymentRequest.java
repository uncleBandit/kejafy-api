package com.pitahmzalendo.kejafy.payment.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** plan is a seller plan code from GET /api/v1/subscriptions/plans, e.g. "STARTER". */
public record InitiateMpesaPaymentRequest(
        @NotBlank(message = "plan is required")
        String plan,

        @NotBlank(message = "phoneNumber is required")
        @Pattern(
                regexp = "^(0[71][0-9]{8}|\\+?254[71][0-9]{8})$",
                message = "phoneNumber must be a valid Safaricom number, e.g. 0712345678"
        )
        String phoneNumber
) {
}
