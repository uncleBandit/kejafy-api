package com.pitahmzalendo.kejafy.listing.controller;

import com.pitahmzalendo.kejafy.config.security.KejafyOidcUser;
import com.pitahmzalendo.kejafy.user.entity.User;
import com.pitahmzalendo.kejafy.listing.dto.request.ListingSearchFilter;
import com.pitahmzalendo.kejafy.listing.dto.response.ListingFeedItemResponse;
import com.pitahmzalendo.kejafy.listing.dto.response.SellerProfileResponse;
import com.pitahmzalendo.kejafy.listing.entity.AmenityType;
import com.pitahmzalendo.kejafy.listing.entity.ListingPurpose;
import com.pitahmzalendo.kejafy.listing.entity.ListingSearchSort;
import com.pitahmzalendo.kejafy.listing.entity.PropertyType;
import com.pitahmzalendo.kejafy.listing.service.ListingFeedService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/**
 * The public, video-first feed. Signed-out guests get locked cards
 * (videos + like only); any signed-in user gets unlocked ones (full
 * detail + exact location) for free. See
 * ListingFeedItemResponse / ListingFeedService for the actual gate.
 */
@RestController
@RequestMapping("/api/v1/feed")
@Tag(name = "Listing Feed", description = "Public listing feed; full details for signed-in users")
@SecurityRequirement(name = "sessionCookie")
@Validated
public class ListingFeedController {

    // A radius search this wide stops being "find a house near me" and
    // starts being "return the whole city" — capped mainly so a mistyped
    // or malicious radiusKm can't turn the WHERE-clause distance filter
    // into a full table scan across every published listing.
    private static final int MAX_RADIUS_KM = 100;

    private final ListingFeedService listingFeedService;

    public ListingFeedController(ListingFeedService listingFeedService) {
        this.listingFeedService = listingFeedService;
    }

    @GetMapping
    @Operation(summary = "Scroll the published-listing feed: featured listings first, then newest")
    public ResponseEntity<Page<ListingFeedItemResponse>> getFeed(
            @AuthenticationPrincipal KejafyOidcUser principal,
            @PageableDefault(size = 10) Pageable pageable
    ) {
        var page = listingFeedService.getFeed(domainUserOrNull(principal), pageable);
        return ResponseEntity.ok(page);
    }

    @GetMapping("/featured")
    @Operation(summary = "Listings featured right now (paid promotion), for a featured strip or carousel")
    public ResponseEntity<Page<ListingFeedItemResponse>> getFeatured(
            @AuthenticationPrincipal KejafyOidcUser principal,
            @PageableDefault(size = 10) Pageable pageable
    ) {
        return ResponseEntity.ok(listingFeedService.getFeatured(domainUserOrNull(principal), pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Open a single published listing")
    public ResponseEntity<ListingFeedItemResponse> getOne(
            @PathVariable Long id,
            @AuthenticationPrincipal KejafyOidcUser principal
    ) {
        var item = listingFeedService.getListing(id, domainUserOrNull(principal));
        return ResponseEntity.ok(item);
    }

    @GetMapping("/sellers/{sellerId}")
    @Operation(summary = "A seller's public profile: name, type, member since and listing counts",
            description = "Guests get the first name only and no photo; contact details never appear. "
                    + "404 for someone who doesn't sell, or whose account is deactivated or suspended.")
    public ResponseEntity<SellerProfileResponse> getSeller(
            @PathVariable Long sellerId,
            @AuthenticationPrincipal KejafyOidcUser principal
    ) {
        return ResponseEntity.ok(listingFeedService.getSeller(sellerId, domainUserOrNull(principal)));
    }

    @GetMapping("/sellers/{sellerId}/listings")
    @Operation(summary = "A seller's published listings, featured first, then newest; gated like the feed")
    public ResponseEntity<Page<ListingFeedItemResponse>> getSellerListings(
            @PathVariable Long sellerId,
            @AuthenticationPrincipal KejafyOidcUser principal,
            @PageableDefault(size = 10) Pageable pageable
    ) {
        return ResponseEntity.ok(listingFeedService.getSellerListings(sellerId, domainUserOrNull(principal), pageable));
    }

    @GetMapping("/search")
    @Operation(summary = "Search the published feed by area/radius, price, bedrooms, property type, "
            + "purpose, nearby amenities and environment factors",
            description = "lat+lng+radiusKm together scope results to a circle around a point (e.g. a map "
                    + "pin or the center of a neighbourhood) — radiusKm without both lat and lng, or "
                    + "sort=DISTANCE without both, is rejected with 400. All other filters are optional "
                    + "and combine with AND; omit a param to not filter on it. The max*/min* environment "
                    + "params are thresholds against a listing's 1-5 EnvironmentProfile scores — a listing "
                    + "with no profile assessed yet never matches a threshold, since an unscored listing "
                    + "can't be verified to meet it.")
    public ResponseEntity<Page<ListingFeedItemResponse>> search(
            @AuthenticationPrincipal KejafyOidcUser principal,
            @Parameter(description = "Search center latitude, e.g. from a map pin")
            @RequestParam(required = false) @DecimalMin("-90") @DecimalMax("90") Double lat,
            @Parameter(description = "Search center longitude")
            @RequestParam(required = false) @DecimalMin("-180") @DecimalMax("180") Double lng,
            @Parameter(description = "Radius in kilometres around lat/lng; requires both to be set. Capped at " + MAX_RADIUS_KM + "km")
            @RequestParam(required = false) @Positive @DecimalMax("" + MAX_RADIUS_KM) Double radiusKm,
            @RequestParam(required = false) PropertyType propertyType,
            @RequestParam(required = false) ListingPurpose purpose,
            @RequestParam(required = false) @Positive BigDecimal minPrice,
            @RequestParam(required = false) @Positive BigDecimal maxPrice,
            @RequestParam(required = false) Integer minBedrooms,
            @RequestParam(required = false) Integer minBathrooms,
            @Parameter(description = "Case-insensitive substring match against the agent-entered area name")
            @RequestParam(required = false) String neighbourhood,
            @Parameter(description = "At most this noisy (1=very quiet, 5=very noisy)")
            @RequestParam(required = false) @Min(1) @Max(5) Integer maxNoiseLevel,
            @Parameter(description = "At most this much flood risk (1=none, 5=severe)")
            @RequestParam(required = false) @Min(1) @Max(5) Integer maxFloodRiskLevel,
            @Parameter(description = "At least this good road access (1=poor, 5=excellent)")
            @RequestParam(required = false) @Min(1) @Max(5) Integer minRoadAccessQuality,
            @Parameter(description = "At least this secure (1=poor, 5=excellent)")
            @RequestParam(required = false) @Min(1) @Max(5) Integer minSecurityLevel,
            @Parameter(description = "At least this reliable a water supply (1=poor, 5=excellent)")
            @RequestParam(required = false) @Min(1) @Max(5) Integer minWaterReliability,
            @Parameter(description = "At least this reliable a power supply (1=poor, 5=excellent)")
            @RequestParam(required = false) @Min(1) @Max(5) Integer minPowerReliability,
            @Parameter(description = "Only listings with at least one nearby amenity of this type, e.g. PRIMARY_SCHOOL")
            @RequestParam(required = false) AmenityType requireAmenityType,
            @RequestParam(defaultValue = "NEWEST") ListingSearchSort sort,
            @PageableDefault(size = 10) Pageable pageable
    ) {
        var filter = new ListingSearchFilter(lat, lng, radiusKm, propertyType, purpose,
                minPrice, maxPrice, minBedrooms, minBathrooms, neighbourhood,
                maxNoiseLevel, maxFloodRiskLevel, minRoadAccessQuality, minSecurityLevel,
                minWaterReliability, minPowerReliability, requireAmenityType, sort);
        var page = listingFeedService.search(domainUserOrNull(principal), filter, pageable);
        return ResponseEntity.ok(page);
    }

    /** Feed endpoints are public; a signed-out guest has no principal. */
    private static User domainUserOrNull(KejafyOidcUser principal) {
        return principal != null ? principal.getDomainUser() : null;
    }
}
