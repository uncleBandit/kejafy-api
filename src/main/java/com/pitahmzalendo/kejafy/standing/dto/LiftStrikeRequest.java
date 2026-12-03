package com.pitahmzalendo.kejafy.standing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LiftStrikeRequest(
        @NotBlank(message = "reason is required")
        @Size(max = 2000)
        String reason
) {
}
