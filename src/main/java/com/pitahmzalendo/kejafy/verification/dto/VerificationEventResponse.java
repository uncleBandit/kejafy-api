package com.pitahmzalendo.kejafy.verification.dto;

import com.pitahmzalendo.kejafy.listing.entity.VerificationLevel;
import com.pitahmzalendo.kejafy.verification.entity.ListingVerificationEvent;
import com.pitahmzalendo.kejafy.verification.entity.VerificationAction;
import com.pitahmzalendo.kejafy.verification.entity.VerificationEvidence;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Admin-only: documents are private references, opened via GET /api/v1/admin/uploads/view. */
public record VerificationEventResponse(
        Long id,
        VerificationAction action,
        VerificationLevel level,
        Set<VerificationEvidence> evidence,
        List<String> documents,
        String notes,
        Long reviewerId,
        String reviewerName,
        Instant createdAt
) {
    public static VerificationEventResponse from(ListingVerificationEvent event) {
        var reviewer = event.getReviewer();
        return new VerificationEventResponse(
                event.getId(),
                event.getAction(),
                event.getLevel(),
                event.getEvidence(),
                event.getDocuments(),
                event.getNotes(),
                reviewer != null ? reviewer.getId() : null,
                reviewer != null ? reviewer.getFirstName() + " " + reviewer.getLastName() : "System",
                event.getCreatedAt()
        );
    }
}
