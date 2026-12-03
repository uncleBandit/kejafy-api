package com.pitahmzalendo.kejafy.featured.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/** Body for creating (POST) or replacing (PUT) a featured package. code is only read on create. */
public record FeaturedPackageRequest(
        @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]{1,19}$",
                message = "code must be 2-20 letters, digits or underscores, starting with a letter")
        String code,

        @NotBlank(message = "name is required")
        @Size(max = 60)
        String name,

        @Size(max = 500)
        String description,

        @NotNull(message = "price is required")
        @DecimalMin(value = "1", message = "price must be at least 1")
        @Digits(integer = 10, fraction = 0, message = "price must be a whole amount")
        BigDecimal price,

        @NotNull(message = "durationDays is required")
        @Min(1) @Max(365)
        Integer durationDays,

        Integer displayOrder,

        Boolean active
) {
}
