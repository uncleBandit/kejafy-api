package com.pitahmzalendo.kejafy.listing.service;

import com.pitahmzalendo.kejafy.listing.dto.response.SellerProfileResponse;
import com.pitahmzalendo.kejafy.user.entity.UserRole;
import com.pitahmzalendo.kejafy.user.repository.UserRepository;

import com.pitahmzalendo.kejafy.listing.dto.request.ListingSearchFilter;
import com.pitahmzalendo.kejafy.listing.dto.response.ListingFeedItemResponse;
import com.pitahmzalendo.kejafy.listing.entity.Listing;
import com.pitahmzalendo.kejafy.listing.entity.ListingLike;
import com.pitahmzalendo.kejafy.listing.entity.ListingStatus;
import com.pitahmzalendo.kejafy.listing.exception.ListingException;
import com.pitahmzalendo.kejafy.listing.exception.ListingNotFoundException;
import com.pitahmzalendo.kejafy.listing.repository.ListingLikeRepository;
import com.pitahmzalendo.kejafy.listing.repository.ListingRepository;
import com.pitahmzalendo.kejafy.listing.util.GeoUtils;
import com.pitahmzalendo.kejafy.user.entity.SellerStanding;
import com.pitahmzalendo.kejafy.user.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * NOTE: this file was referenced by ListingFeedController and by
 * javadoc elsewhere (Listing, ListingFeedItemResponse) but wasn't
 * present in the uploaded zip. Reconstructed here from that contract —
 * getFeed/getListing behave the way the existing call sites and the
 * locked/unlocked split in ListingFeedItemResponse imply. If your real
 * project already has a different implementation, treat this as a
 * reference for the new search() method and diff the rest rather than
 * overwriting blind.
 *
 * The gate itself: PUBLISHED listings are visible to everyone, and any
 * signed-in user gets the unlocked card — title/description/price/exact
 * location — for free. Seekers don't pay; sellers do (see
 * SubscriptionService). Signed-out guests, who reach these methods with
 * a null user, get locked(): id, videos, like/comment counts, and
 * optionally distanceKm when the request was a geo search. Signing up is
 * free, so this only keeps exact pins away from anonymous scrapers and
 * nudges guests to create an account.
 */
@Service
@Transactional(readOnly = true)
public class ListingFeedService {

    private final ListingRepository listingRepository;
    private final ListingLikeRepository listingLikeRepository;
    private final UserRepository userRepository;

    public ListingFeedService(ListingRepository listingRepository,
                              ListingLikeRepository listingLikeRepository,
                              UserRepository userRepository) {
        this.listingRepository = listingRepository;
        this.listingLikeRepository = listingLikeRepository;
        this.userRepository = userRepository;
    }

    public Page<ListingFeedItemResponse> getFeed(User user, Pageable pageable) {
        // Page/size only: ordering (featured first, then newest) is fixed in the query.
        Page<Listing> page = listingRepository.findFeedFeaturedFirst(
                ListingStatus.PUBLISHED, LocalDateTime.now(),
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
        boolean unlocked = hasFullAccess(user);
        Set<Long> likedIds = likedListingIds(user, page);
        return page.map(listing -> toResponse(listing, unlocked, likedIds, null, null));
    }

    /** Listings featured right now, for the app's featured strip. */
    public Page<ListingFeedItemResponse> getFeatured(User user, Pageable pageable) {
        Page<Listing> page = listingRepository.findFeatured(
                ListingStatus.PUBLISHED, LocalDateTime.now(),
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
        boolean unlocked = hasFullAccess(user);
        Set<Long> likedIds = likedListingIds(user, page);
        return page.map(listing -> toResponse(listing, unlocked, likedIds, null, null));
    }

    public ListingFeedItemResponse getListing(Long id, User user) {
        Listing listing = listingRepository.findById(id)
                .filter(l -> l.getStatus() == ListingStatus.PUBLISHED)
                .filter(l -> !l.isFlaggedForReview())
                .filter(l -> l.getAgent().getSellerStanding() != SellerStanding.SUSPENDED)
                .orElseThrow(() -> new ListingNotFoundException("Listing not found."));

        boolean unlocked = hasFullAccess(user);
        boolean likedByMe = user != null && listingLikeRepository.existsByListingAndUser(listing, user);
        return toResponse(listing, unlocked, likedByMe);
    }

    /**
     * A seller's public profile. Only someone who sells (an approved seller,
     * or anyone with a live listing) has one; a deactivated or suspended
     * seller's profile is hidden the same way their listings are.
     */
    public SellerProfileResponse getSeller(Long sellerId, User user) {
        User seller = publicSeller(sellerId);
        long live = listingRepository.countPublicBySeller(sellerId, ListingStatus.PUBLISHED, false);
        long verified = listingRepository.countPublicBySeller(sellerId, ListingStatus.PUBLISHED, true);
        if (live == 0 && seller.getSellerType() == null && seller.getRole() != UserRole.AGENT) {
            throw new ListingNotFoundException("Seller not found.");
        }
        return SellerProfileResponse.of(seller, hasFullAccess(user), live, verified);
    }

    /** The listings on a seller's profile: featured first, then newest; gated like the feed. */
    public Page<ListingFeedItemResponse> getSellerListings(Long sellerId, User user, Pageable pageable) {
        publicSeller(sellerId);
        Page<Listing> page = listingRepository.findPublicBySeller(
                sellerId, ListingStatus.PUBLISHED, LocalDateTime.now(),
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
        boolean unlocked = hasFullAccess(user);
        Set<Long> likedIds = likedListingIds(user, page);
        return page.map(listing -> toResponse(listing, unlocked, likedIds, null, null));
    }

    private User publicSeller(Long sellerId) {
        return userRepository.findById(sellerId)
                .filter(User::isActive)
                .filter(u -> u.getSellerStanding() != SellerStanding.SUSPENDED)
                .orElseThrow(() -> new ListingNotFoundException("Seller not found."));
    }

    /**
     * Geo/radius + attribute search — GET /api/v1/feed/search. Same
     * locked/unlocked gating as getFeed; the filter itself (price range,
     * bedrooms, property type, radius) applies before the sign-in gate,
     * so a guest can narrow down candidates by area and budget and see
     * locked cards, without getting the exact pin until they sign in.
     */
    public Page<ListingFeedItemResponse> search(User user, ListingSearchFilter filter, Pageable pageable) {
        validate(filter);

        Page<Listing> page = listingRepository.search(
                filter.lat(),
                filter.lng(),
                filter.radiusKm(),
                filter.propertyType() != null ? filter.propertyType().name() : null,
                filter.purpose() != null ? filter.purpose().name() : null,
                filter.minPrice(),
                filter.maxPrice(),
                filter.minBedrooms(),
                filter.minBathrooms(),
                blankToNull(filter.neighbourhood()),
                filter.maxNoiseLevel(),
                filter.maxFloodRiskLevel(),
                filter.minRoadAccessQuality(),
                filter.minSecurityLevel(),
                filter.minWaterReliability(),
                filter.minPowerReliability(),
                filter.requireAmenityType() != null ? filter.requireAmenityType().name() : null,
                (filter.sort() != null ? filter.sort() : com.pitahmzalendo.kejafy.listing.entity.ListingSearchSort.NEWEST).name(),
                LocalDateTime.now(),
                // Page/size only. The endpoint's own ?sort=PRICE_ASC|DISTANCE|… param
                // also binds to Pageable's sort, and Spring Data would append it to
                // the native query as "order by l.DISTANCE" (invalid SQL). Ordering
                // is already handled inside the query via the sort argument above.
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize())
        );

        boolean unlocked = hasFullAccess(user);
        Set<Long> likedIds = likedListingIds(user, page);
        return page.map(listing -> toResponse(listing, unlocked, likedIds, filter.lat(), filter.lng()));
    }

    // Kept in sync with ListingFeedController.MAX_RADIUS_KM (100). The
    // controller's @DecimalMax rejects an over-cap value before it's
    // even bound to a filter, but re-checking here means search() is
    // still safe against a full-feed-width table scan if it's ever
    // called from somewhere other than that one @RequestParam path.
    private static final double MAX_RADIUS_KM = 100;

    private void validate(ListingSearchFilter filter) {
        if (filter.radiusKm() != null && !filter.hasCenter()) {
            throw new ListingException("radiusKm requires both lat and lng.");
        }
        if (filter.radiusKm() != null && filter.radiusKm() <= 0) {
            throw new ListingException("radiusKm must be positive.");
        }
        if (filter.radiusKm() != null && filter.radiusKm() > MAX_RADIUS_KM) {
            throw new ListingException("radiusKm cannot exceed " + (int) MAX_RADIUS_KM + "km.");
        }
        if (filter.sort() == com.pitahmzalendo.kejafy.listing.entity.ListingSearchSort.DISTANCE && !filter.hasCenter()) {
            throw new ListingException("sort=DISTANCE requires both lat and lng.");
        }
        if (filter.minPrice() != null && filter.maxPrice() != null
                && filter.minPrice().compareTo(filter.maxPrice()) > 0) {
            throw new ListingException("minPrice cannot be greater than maxPrice.");
        }
    }

    // user is null for a signed-out guest (GET /api/v1/feed/** is public):
    // guests always get locked cards and never have likes.

    private boolean hasFullAccess(User user) {
        return user != null;
    }

    private Set<Long> likedListingIds(User user, Page<Listing> page) {
        if (user == null) {
            return Set.of();
        }
        return listingLikeRepository.findByUserAndListingIn(user, page.getContent()).stream()
                .map(ListingLike::getListing)
                .map(Listing::getId)
                .collect(Collectors.toSet());
    }

    private ListingFeedItemResponse toResponse(Listing listing, boolean unlocked,
                                               Set<Long> likedIds, Double centerLat, Double centerLng) {
        boolean likedByMe = likedIds.contains(listing.getId());
        Double distanceKm = GeoUtils.distanceKmOrNull(centerLat, centerLng, listing.getLatitude(), listing.getLongitude());
        return unlocked
                ? ListingFeedItemResponse.unlocked(listing, likedByMe, distanceKm)
                : ListingFeedItemResponse.locked(listing, likedByMe, distanceKm);
    }

    private ListingFeedItemResponse toResponse(Listing listing, boolean unlocked, boolean likedByMe) {
        return unlocked
                ? ListingFeedItemResponse.unlocked(listing, likedByMe)
                : ListingFeedItemResponse.locked(listing, likedByMe);
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}