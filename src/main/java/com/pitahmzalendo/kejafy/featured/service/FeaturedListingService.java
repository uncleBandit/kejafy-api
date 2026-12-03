package com.pitahmzalendo.kejafy.featured.service;

import com.pitahmzalendo.kejafy.featured.dto.FeaturedPackageRequest;
import com.pitahmzalendo.kejafy.featured.entity.FeaturedPackage;
import com.pitahmzalendo.kejafy.featured.exception.FeaturedException;
import com.pitahmzalendo.kejafy.featured.exception.FeaturedPackageNotFoundException;
import com.pitahmzalendo.kejafy.featured.repository.FeaturedPackageRepository;
import com.pitahmzalendo.kejafy.listing.entity.Listing;
import com.pitahmzalendo.kejafy.listing.entity.ListingStatus;
import com.pitahmzalendo.kejafy.listing.exception.ListingAccessException;
import com.pitahmzalendo.kejafy.listing.exception.ListingNotFoundException;
import com.pitahmzalendo.kejafy.listing.repository.ListingRepository;
import com.pitahmzalendo.kejafy.standing.service.StandingService;
import com.pitahmzalendo.kejafy.user.entity.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Featured listings: the packages admins sell, the checks before a seller
 * can pay to feature a listing, and applying featured time once paid (or
 * when an admin grants it).
 *
 * Trust comes first: only VERIFIED listings can be featured, by purchase
 * or by an admin grant. Featuring buys placement, never credibility, and
 * verification itself can't be bought. A listing that loses its
 * verification stops showing as featured (its time keeps running).
 *
 * The flow: seller picks a package for one of their verified, PUBLISHED
 * listings →
 * PaymentService checks it here (requireFeaturable) and charges the
 * package price → on confirmed payment PaymentService calls applyFeature
 * with the days recorded on the payment. Featured time stacks, so buying
 * again extends it. Nothing needs to run when it expires: feed queries
 * compare featured_until with the current time.
 *
 * Featuring is sold separately from plans and is paid even during the
 * launch free period.
 */
@Service
@Transactional(readOnly = true)
public class FeaturedListingService {

    private static final Logger log = LoggerFactory.getLogger(FeaturedListingService.class);

    private final FeaturedPackageRepository packageRepository;
    private final ListingRepository listingRepository;
    private final StandingService standingService;

    public FeaturedListingService(FeaturedPackageRepository packageRepository,
                                  ListingRepository listingRepository,
                                  StandingService standingService) {
        this.packageRepository = packageRepository;
        this.listingRepository = listingRepository;
        this.standingService = standingService;
    }

    // ---------------------------------------------------------------
    // Packages
    // ---------------------------------------------------------------

    public List<FeaturedPackage> activePackages() {
        return packageRepository.findByActiveTrueOrderByDisplayOrderAscIdAsc();
    }

    public List<FeaturedPackage> allPackages() {
        return packageRepository.findAllByOrderByDisplayOrderAscIdAsc();
    }

    public FeaturedPackage getPackage(String code) {
        return packageRepository.findByCode(normalize(code))
                .orElseThrow(() -> new FeaturedPackageNotFoundException(code));
    }

    @Transactional
    public FeaturedPackage createPackage(FeaturedPackageRequest request) {
        if (request.code() == null || request.code().isBlank()) {
            throw new FeaturedException("code is required when creating a featured package.");
        }
        String code = normalize(request.code());
        if (packageRepository.existsByCode(code)) {
            throw new FeaturedException("A featured package with code " + code + " already exists.");
        }
        FeaturedPackage pkg = new FeaturedPackage(code);
        apply(pkg, request);
        pkg = packageRepository.save(pkg);
        log.info("Featured package created: code={} price={} days={}", code, pkg.getPrice(), pkg.getDurationDays());
        return pkg;
    }

    @Transactional
    public FeaturedPackage updatePackage(String code, FeaturedPackageRequest request) {
        FeaturedPackage pkg = getPackage(code);
        apply(pkg, request);
        log.info("Featured package updated: code={} price={} days={} active={}",
                pkg.getCode(), pkg.getPrice(), pkg.getDurationDays(), pkg.isActive());
        return pkg;
    }

    private void apply(FeaturedPackage pkg, FeaturedPackageRequest request) {
        pkg.setName(request.name().trim());
        pkg.setDescription(request.description() == null || request.description().isBlank()
                ? null : request.description().trim());
        pkg.setPrice(request.price());
        pkg.setDurationDays(request.durationDays());
        if (request.displayOrder() != null) {
            pkg.setDisplayOrder(request.displayOrder());
        }
        if (request.active() != null) {
            pkg.setActive(request.active());
        }
    }

    // ---------------------------------------------------------------
    // Buying and applying featured time
    // ---------------------------------------------------------------

    /** What a seller is about to pay for, once every check has passed. */
    public record FeatureOrder(Listing listing, FeaturedPackage featuredPackage) {
    }

    /**
     * Checks before taking money: the package is on sale, the listing
     * exists, belongs to the seller, is live (PUBLISHED and not flagged)
     * and has been verified by an admin, and the seller isn't restricted
     * (see StandingService). Featuring a draft or a listing in review isn't allowed,
     * because it could still be rejected after the seller has paid.
     */
    public FeatureOrder requireFeaturable(User seller, Long listingId, String packageCode) {
        FeaturedPackage pkg = packageRepository.findByCode(normalize(packageCode))
                .filter(FeaturedPackage::isActive)
                .orElseThrow(() -> new FeaturedException(
                        "Featured package " + packageCode + " is not available."));
        Listing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> new ListingNotFoundException("Listing not found."));
        if (!listing.isOwnedBy(seller)) {
            throw new ListingAccessException("You can only feature your own listings.");
        }
        if (listing.getStatus() != ListingStatus.PUBLISHED || listing.isFlaggedForReview()) {
            throw new FeaturedException("Only live (published) listings can be featured.");
        }
        requireVerified(listing);
        standingService.requireCanFeature(seller);
        return new FeatureOrder(listing, pkg);
    }

    /**
     * Called by PaymentService once a feature payment is confirmed. Applied
     * even if the listing has since been archived: the seller paid, and the
     * time shows again if the listing goes back live while it lasts.
     */
    @Transactional
    public void applyFeature(Long listingId, int days) {
        Listing listing = listingRepository.findById(listingId).orElse(null);
        if (listing == null) {
            log.warn("Feature payment confirmed for missing listingId={}; nothing to apply", listingId);
            return;
        }
        listing.extendFeature(days);
        log.info("Listing featured: listingId={} days={} until={}", listingId, days, listing.getFeaturedUntil());
    }

    /** Admin: feature a verified listing for free (e.g. a promotion or a refund in kind). */
    @Transactional
    public Listing grantFeature(Long listingId, int days) {
        Listing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> new ListingNotFoundException("Listing not found."));
        requireVerified(listing);
        listing.extendFeature(days);
        log.info("Admin featured listingId={} for {} days, until {}", listingId, days, listing.getFeaturedUntil());
        return listing;
    }

    /** Admin: stop featuring a listing now. Any paid time left is forfeited. */
    @Transactional
    public Listing removeFeature(Long listingId) {
        Listing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> new ListingNotFoundException("Listing not found."));
        listing.clearFeature();
        log.info("Admin removed featuring from listingId={}", listingId);
        return listing;
    }

    private static void requireVerified(Listing listing) {
        if (!listing.isVerified()) {
            throw new FeaturedException("Only verified listings can be featured. Verification is done by "
                    + "the KejaFy team and can't be bought; featuring only adds placement.");
        }
    }

    private static String normalize(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }
}
