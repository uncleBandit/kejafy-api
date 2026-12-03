package com.pitahmzalendo.kejafy.featured.controller;

import com.pitahmzalendo.kejafy.featured.dto.AdminFeatureListingRequest;
import com.pitahmzalendo.kejafy.featured.dto.FeaturedPackageRequest;
import com.pitahmzalendo.kejafy.featured.dto.FeaturedPackageResponse;
import com.pitahmzalendo.kejafy.featured.entity.FeaturedPackage;
import com.pitahmzalendo.kejafy.featured.service.FeaturedListingService;
import com.pitahmzalendo.kejafy.listing.dto.response.ListingDetailResponse;
import com.pitahmzalendo.kejafy.subscription.config.SubscriptionProperties;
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
@RequestMapping("/api/v1/admin/featured")
@Tag(name = "Admin: Featured Listings", description = "Manage featured packages and feature listings directly")
@SecurityRequirement(name = "sessionCookie")
@PreAuthorize("hasRole('ADMIN')")
public class AdminFeaturedController {

    private final FeaturedListingService featuredListingService;
    private final SubscriptionProperties properties;

    public AdminFeaturedController(FeaturedListingService featuredListingService, SubscriptionProperties properties) {
        this.featuredListingService = featuredListingService;
        this.properties = properties;
    }

    @GetMapping("/packages")
    @Operation(summary = "Every featured package, including deactivated ones")
    public ResponseEntity<List<FeaturedPackageResponse>> getPackages() {
        return ResponseEntity.ok(featuredListingService.allPackages().stream().map(this::toResponse).toList());
    }

    @PostMapping("/packages")
    @Operation(summary = "Create a featured package")
    public ResponseEntity<FeaturedPackageResponse> createPackage(@Valid @RequestBody FeaturedPackageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(toResponse(featuredListingService.createPackage(request)));
    }

    @PutMapping("/packages/{code}")
    @Operation(summary = "Replace a package's name, price, days, order or active flag (future purchases only)")
    public ResponseEntity<FeaturedPackageResponse> updatePackage(
            @PathVariable String code,
            @Valid @RequestBody FeaturedPackageRequest request
    ) {
        return ResponseEntity.ok(toResponse(featuredListingService.updatePackage(code, request)));
    }

    @PostMapping("/listings/{listingId}")
    @Operation(summary = "Feature a listing for free, adding days on top of any featured time left")
    public ResponseEntity<ListingDetailResponse> featureListing(
            @PathVariable Long listingId,
            @Valid @RequestBody AdminFeatureListingRequest request
    ) {
        return ResponseEntity.ok(ListingDetailResponse.from(
                featuredListingService.grantFeature(listingId, request.days())));
    }

    @DeleteMapping("/listings/{listingId}")
    @Operation(summary = "Stop featuring a listing now (any time left, paid or not, is removed)")
    public ResponseEntity<ListingDetailResponse> unfeatureListing(@PathVariable Long listingId) {
        return ResponseEntity.ok(ListingDetailResponse.from(featuredListingService.removeFeature(listingId)));
    }

    private FeaturedPackageResponse toResponse(FeaturedPackage pkg) {
        return FeaturedPackageResponse.from(pkg, properties.getCurrency());
    }
}
