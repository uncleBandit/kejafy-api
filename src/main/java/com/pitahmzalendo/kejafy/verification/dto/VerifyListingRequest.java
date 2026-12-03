package com.pitahmzalendo.kejafy.verification.dto;

import com.pitahmzalendo.kejafy.listing.entity.VerificationLevel;
import com.pitahmzalendo.kejafy.verification.entity.VerificationEvidence;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Set;

/**
 * POST /api/v1/admin/verification/listings/{id}/verify.
 *
 * evidence: what the decision was based on (at least one). INSPECTED needs
 * SITE_VISIT; OTHER needs notes.
 * documents: optional "private://verification-evidence/..." references,
 * uploaded first via POST /api/v1/uploads with purpose VERIFICATION_EVIDENCE.
 */
public record VerifyListingRequest(
        @NotNull(message = "level is required")
        VerificationLevel level,

        @NotEmpty(message = "List the evidence this verification is based on")
        Set<VerificationEvidence> evidence,

        @Size(max = 10, message = "At most 10 documents")
        List<@NotBlank @Size(max = 500) String> documents,

        @Size(max = 2000)
        String notes
) {
}
