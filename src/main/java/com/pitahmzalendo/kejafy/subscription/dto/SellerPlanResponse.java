package com.pitahmzalendo.kejafy.subscription.dto;

import com.pitahmzalendo.kejafy.subscription.entity.SellerPlan;

import java.math.BigDecimal;

/** A plan as shown to sellers (active ones) and admins (all). listingLimit null = unlimited. */
public record SellerPlanResponse(
        String code,
        String name,
        String description,
        BigDecimal price,
        String currency,
        Integer listingLimit,
        boolean unlimitedListings,
        int durationMonths,
        boolean active,
        int displayOrder
) {
    public static SellerPlanResponse from(SellerPlan plan, String currency) {
        return new SellerPlanResponse(
                plan.getCode(),
                plan.getName(),
                plan.getDescription(),
                plan.getPrice(),
                currency,
                plan.getListingLimit(),
                plan.getListingLimit() == null,
                plan.getDurationMonths(),
                plan.isActive(),
                plan.getDisplayOrder()
        );
    }
}
