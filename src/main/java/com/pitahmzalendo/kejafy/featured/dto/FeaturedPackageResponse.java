package com.pitahmzalendo.kejafy.featured.dto;

import com.pitahmzalendo.kejafy.featured.entity.FeaturedPackage;

import java.math.BigDecimal;

public record FeaturedPackageResponse(
        String code,
        String name,
        String description,
        BigDecimal price,
        String currency,
        int durationDays,
        boolean active,
        int displayOrder
) {
    public static FeaturedPackageResponse from(FeaturedPackage pkg, String currency) {
        return new FeaturedPackageResponse(pkg.getCode(), pkg.getName(), pkg.getDescription(), pkg.getPrice(),
                currency, pkg.getDurationDays(), pkg.isActive(), pkg.getDisplayOrder());
    }
}
