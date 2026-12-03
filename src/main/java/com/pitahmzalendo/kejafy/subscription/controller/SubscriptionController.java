package com.pitahmzalendo.kejafy.subscription.controller;

import com.pitahmzalendo.kejafy.config.security.KejafyOidcUser;
import com.pitahmzalendo.kejafy.subscription.config.SubscriptionProperties;
import com.pitahmzalendo.kejafy.subscription.dto.MembershipResponse;
import com.pitahmzalendo.kejafy.subscription.dto.SellerPlanResponse;
import com.pitahmzalendo.kejafy.subscription.entity.SubscriptionSettings;
import com.pitahmzalendo.kejafy.subscription.service.SellerPlanService;
import com.pitahmzalendo.kejafy.subscription.service.SubscriptionService;
import com.pitahmzalendo.kejafy.user.entity.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/subscriptions")
@Tag(name = "Subscriptions", description = "Seller plans, listing limits and prices")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;
    private final SellerPlanService sellerPlanService;
    private final SubscriptionProperties properties;

    public SubscriptionController(SubscriptionService subscriptionService,
                                  SellerPlanService sellerPlanService,
                                  SubscriptionProperties properties) {
        this.subscriptionService = subscriptionService;
        this.sellerPlanService = sellerPlanService;
        this.properties = properties;
    }

    @GetMapping("/me")
    @Operation(summary = "The caller's seller plan and listing usage, the free period, and every plan on offer")
    public ResponseEntity<MembershipResponse> getMine(@AuthenticationPrincipal KejafyOidcUser principal) {
        User user = principal.getDomainUser();
        SubscriptionSettings settings = subscriptionService.settings();
        boolean freePeriod = settings.isFreePeriodActive(Instant.now());
        var current = subscriptionService.currentPlan(user);
        var limit = subscriptionService.listingLimitFor(user);
        return ResponseEntity.ok(new MembershipResponse(
                freePeriod,
                settings.getFreePeriodEndsAt(),
                current.isPresent(),
                current.map(p -> p.plan().getCode()).orElse(null),
                current.map(p -> p.plan().getName()).orElse(null),
                current.map(p -> p.subscription().getExpiresAt()).orElse(null),
                limit.isPresent() ? limit.getAsInt() : null,
                subscriptionService.activeListingCount(user),
                settings.getFreeListingLimit(),
                !freePeriod,
                activePlans()
        ));
    }

    @GetMapping("/plans")
    @Operation(summary = "Plans currently on offer, in display order")
    public ResponseEntity<List<SellerPlanResponse>> getPlans() {
        return ResponseEntity.ok(activePlans());
    }

    private List<SellerPlanResponse> activePlans() {
        return sellerPlanService.activePlans().stream()
                .map(plan -> SellerPlanResponse.from(plan, properties.getCurrency()))
                .toList();
    }
}
