package com.pitahmzalendo.kejafy.subscription.dto;

import com.pitahmzalendo.kejafy.subscription.entity.SubscriptionPlan;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Whether the caller currently has full access, and what each plan costs,
 * so the app can show the right state and a paywall from one call.
 */
public record MembershipResponse(
        boolean active,
        SubscriptionPlan plan,
        Instant expiresAt,
        List<PlanPrice> plans
) {
    public record PlanPrice(SubscriptionPlan plan, BigDecimal amount, String currency) {
    }
}
