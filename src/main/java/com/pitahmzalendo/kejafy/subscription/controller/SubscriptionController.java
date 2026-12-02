package com.pitahmzalendo.kejafy.subscription.controller;

import com.pitahmzalendo.kejafy.config.security.KejafyOidcUser;
import com.pitahmzalendo.kejafy.payment.pricing.SubscriptionPricing;
import com.pitahmzalendo.kejafy.subscription.dto.MembershipResponse;
import com.pitahmzalendo.kejafy.subscription.entity.Subscription;
import com.pitahmzalendo.kejafy.subscription.entity.SubscriptionPlan;
import com.pitahmzalendo.kejafy.subscription.service.SubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;

@RestController
@RequestMapping("/api/v1/subscriptions")
@Tag(name = "Subscriptions", description = "The caller's membership and plan prices")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;
    private final SubscriptionPricing pricing;

    public SubscriptionController(SubscriptionService subscriptionService, SubscriptionPricing pricing) {
        this.subscriptionService = subscriptionService;
        this.pricing = pricing;
    }

    @GetMapping("/me")
    @Operation(summary = "Whether the caller has an active membership, plus current plan prices")
    public ResponseEntity<MembershipResponse> getMine(@AuthenticationPrincipal KejafyOidcUser principal) {
        var current = subscriptionService.currentSubscription(principal.getDomainUser());
        var plans = Arrays.stream(SubscriptionPlan.values())
                .map(plan -> new MembershipResponse.PlanPrice(plan, pricing.amountFor(plan), pricing.getCurrency()))
                .toList();
        return ResponseEntity.ok(new MembershipResponse(
                current.isPresent(),
                current.map(Subscription::getPlan).orElse(null),
                current.map(Subscription::getExpiresAt).orElse(null),
                plans
        ));
    }
}
