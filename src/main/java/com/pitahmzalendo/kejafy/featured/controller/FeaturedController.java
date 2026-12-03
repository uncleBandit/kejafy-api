package com.pitahmzalendo.kejafy.featured.controller;

import com.pitahmzalendo.kejafy.featured.dto.FeaturedPackageResponse;
import com.pitahmzalendo.kejafy.featured.service.FeaturedListingService;
import com.pitahmzalendo.kejafy.subscription.config.SubscriptionProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * What a seller can buy to feature a listing. Paying goes through
 * POST /api/v1/payments/featured/mpesa/initiate or .../stripe/initiate.
 */
@RestController
@RequestMapping("/api/v1/featured")
@Tag(name = "Featured Listings", description = "Packages sellers can buy to feature a listing")
@SecurityRequirement(name = "sessionCookie")
public class FeaturedController {

    private final FeaturedListingService featuredListingService;
    private final SubscriptionProperties properties;

    public FeaturedController(FeaturedListingService featuredListingService, SubscriptionProperties properties) {
        this.featuredListingService = featuredListingService;
        this.properties = properties;
    }

    @GetMapping("/packages")
    @Operation(summary = "Featured packages currently on sale, in display order")
    public ResponseEntity<List<FeaturedPackageResponse>> getPackages() {
        return ResponseEntity.ok(featuredListingService.activePackages().stream()
                .map(pkg -> FeaturedPackageResponse.from(pkg, properties.getCurrency()))
                .toList());
    }
}
