package com.pitahmzalendo.kejafy.subscription.controller;

import com.pitahmzalendo.kejafy.subscription.config.SubscriptionProperties;
import com.pitahmzalendo.kejafy.subscription.dto.SellerPlanRequest;
import com.pitahmzalendo.kejafy.subscription.dto.SellerPlanResponse;
import com.pitahmzalendo.kejafy.subscription.dto.SubscriptionSettingsRequest;
import com.pitahmzalendo.kejafy.subscription.dto.SubscriptionSettingsResponse;
import com.pitahmzalendo.kejafy.subscription.service.SellerPlanService;
import com.pitahmzalendo.kejafy.subscription.service.SubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/subscriptions")
@Tag(name = "Admin: Subscriptions", description = "Manage seller plans, prices and the launch free period")
@SecurityRequirement(name = "sessionCookie")
@PreAuthorize("hasRole('ADMIN')")
public class AdminSubscriptionController {

    private final SellerPlanService sellerPlanService;
    private final SubscriptionService subscriptionService;
    private final SubscriptionProperties properties;

    public AdminSubscriptionController(SellerPlanService sellerPlanService,
                                       SubscriptionService subscriptionService,
                                       SubscriptionProperties properties) {
        this.sellerPlanService = sellerPlanService;
        this.subscriptionService = subscriptionService;
        this.properties = properties;
    }

    @GetMapping("/settings")
    @Operation(summary = "Free period end date and cap, and the free-tier listing limit")
    public ResponseEntity<SubscriptionSettingsResponse> getSettings() {
        return ResponseEntity.ok(SubscriptionSettingsResponse.from(subscriptionService.settings(), properties.getCurrency()));
    }

    @PutMapping("/settings")
    @Operation(
            summary = "Change the free period (end date and per-seller cap) and free-tier listing limit",
            description = "freePeriodEndsAt null or in the past ends the free period now, so plan limits "
                    + "apply immediately. freePeriodListingLimit caps each seller during the free period "
                    + "(or send freePeriodUnlimited=true). Listings already live are never taken down."
    )
    public ResponseEntity<SubscriptionSettingsResponse> updateSettings(
            @Valid @RequestBody SubscriptionSettingsRequest request
    ) {
        var settings = sellerPlanService.updateSettings(request);
        return ResponseEntity.ok(SubscriptionSettingsResponse.from(settings, properties.getCurrency()));
    }

    @GetMapping("/plans")
    @Operation(summary = "Every plan, including deactivated ones")
    public ResponseEntity<List<SellerPlanResponse>> getPlans() {
        return ResponseEntity.ok(sellerPlanService.allPlans().stream().map(this::toResponse).toList());
    }

    @PostMapping("/plans")
    @Operation(summary = "Create a plan")
    public ResponseEntity<SellerPlanResponse> createPlan(@Valid @RequestBody SellerPlanRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(sellerPlanService.createPlan(request)));
    }

    @PutMapping("/plans/{code}")
    @Operation(
            summary = "Replace a plan's name, price, limit, length, order or active flag",
            description = "A new price applies to future purchases only. A new listing limit applies "
                    + "immediately to sellers already on the plan. Set active=false to stop selling it; "
                    + "current subscribers keep it until it expires."
    )
    public ResponseEntity<SellerPlanResponse> updatePlan(
            @PathVariable String code,
            @Valid @RequestBody SellerPlanRequest request
    ) {
        return ResponseEntity.ok(toResponse(sellerPlanService.updatePlan(code, request)));
    }

    private SellerPlanResponse toResponse(com.pitahmzalendo.kejafy.subscription.entity.SellerPlan plan) {
        return SellerPlanResponse.from(plan, properties.getCurrency());
    }
}
