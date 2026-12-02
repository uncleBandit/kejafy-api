package com.pitahmzalendo.kejafy.upload.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateUploadRequest(
        @NotNull(message = "purpose is required")
        UploadPurpose purpose,
        @NotBlank(message = "contentType is required")
        String contentType,
        @NotNull(message = "sizeBytes is required")
        @Positive(message = "sizeBytes must be positive")
        Long sizeBytes
) {
}
