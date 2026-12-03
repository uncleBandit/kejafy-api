package com.pitahmzalendo.kejafy.payment.dto.request;

import jakarta.validation.constraints.NotBlank;

/** plan is a seller plan code from GET /api/v1/subscriptions/plans, e.g. "STARTER". */
public record InitiateCardPaymentRequest(
        @NotBlank(message = "plan is required")
        String plan
) {
}
