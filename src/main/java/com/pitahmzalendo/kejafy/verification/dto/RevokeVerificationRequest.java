package com.pitahmzalendo.kejafy.verification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * A reason is required: it's what the audit trail shows for the revocation.
 *
 * misleading=true when the listing misrepresented the property (fake
 * photos, wrong location, not actually available). That gives the seller a
 * strike; leave it false for innocent changes (property let, details
 * outdated). The reason is shown to the seller with the strike.
 */
public record RevokeVerificationRequest(
        @NotBlank(message = "reason is required")
        @Size(max = 2000)
        String reason,

        boolean misleading
) {
}
