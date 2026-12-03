package com.pitahmzalendo.kejafy.standing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** notes are shown to the seller: explain what they did and what to fix. */
public record IssueStrikeRequest(
        @NotBlank(message = "notes are required")
        @Size(max = 2000)
        String notes
) {
}
