package com.pitahmzalendo.kejafy.user.dto.request;

import jakarta.validation.constraints.NotBlank;

public record GoogleSignInRequest(
        @NotBlank(message = "idToken is required")
        String idToken
) {
}
