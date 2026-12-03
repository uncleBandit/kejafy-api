package com.pitahmzalendo.kejafy.standing.service;

import com.pitahmzalendo.kejafy.listing.entity.Listing;
import com.pitahmzalendo.kejafy.standing.entity.SellerStrike;
import com.pitahmzalendo.kejafy.standing.entity.StrikeReason;
import com.pitahmzalendo.kejafy.standing.exception.StandingException;
import com.pitahmzalendo.kejafy.standing.exception.StrikeException;
import com.pitahmzalendo.kejafy.standing.repository.SellerStrikeRepository;
import com.pitahmzalendo.kejafy.user.entity.SellerStanding;
import com.pitahmzalendo.kejafy.user.entity.User;
import com.pitahmzalendo.kejafy.user.entity.UserRole;
import com.pitahmzalendo.kejafy.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.Period;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.EnumSet;
import java.util.List;

/**
 * Seller account standing: repeated misleading listings cost a seller
 * their privileges, so trust is protected by more than a per-listing badge.
 *
 * Strikes come from:
 *  - an admin upholding a report against one of the seller's listings
 *    (ReportService), or
 *  - an admin removing a listing's verification as misleading
 *    (VerificationService).
 * Both are deduplicated per listing: one incident (however many people
 * reported it) is one strike while that strike is active. Admins can also
 * issue a strike directly, and lift any strike with a reason.
 *
 * Standing, by active strikes (lifted or older than 12 months don't count):
 *   0 GOOD, 1 WARNING, 2 RESTRICTED, 3+ SUSPENDED (see SellerStanding).
 * It's stored on User and recomputed whenever a strike is issued or
 * lifted, plus a nightly sweep for strikes that expired.
 */
@Service
@Transactional
public class StandingService {

    private static final Logger log = LoggerFactory.getLogger(StandingService.class);

    public static final int WARNING_AT = 1;
    public static final int RESTRICTED_AT = 2;
    public static final int SUSPENDED_AT = 3;
    public static final int STRIKE_EXPIRY_MONTHS = 12;

    private final SellerStrikeRepository strikeRepository;
    private final UserRepository userRepository;

    public StandingService(SellerStrikeRepository strikeRepository, UserRepository userRepository) {
        this.strikeRepository = strikeRepository;
        this.userRepository = userRepository;
    }

    public static SellerStanding standingFor(long activeStrikes) {
        if (activeStrikes >= SUSPENDED_AT) return SellerStanding.SUSPENDED;
        if (activeStrikes >= RESTRICTED_AT) return SellerStanding.RESTRICTED;
        if (activeStrikes >= WARNING_AT) return SellerStanding.WARNING;
        return SellerStanding.GOOD;
    }

    // ---------------------------------------------------------------
    // Reads and enforcement
    // ---------------------------------------------------------------

    /** Read fresh from the database, never from a possibly stale principal. */
    @Transactional(readOnly = true)
    public SellerStanding currentStanding(User user) {
        if (user == null || user.getId() == null) {
            return SellerStanding.GOOD;
        }
        return userRepository.findSellerStanding(user.getId()).orElse(SellerStanding.GOOD);
    }

    @Transactional(readOnly = true)
    public long activeStrikeCount(Long sellerId) {
        return strikeRepository.countActive(sellerId, Instant.now());
    }

    @Transactional(readOnly = true)
    public List<SellerStrike> strikes(Long sellerId) {
        return strikeRepository.findBySellerIdOrderByCreatedAtDesc(sellerId);
    }

    @Transactional(readOnly = true)
    public void requireCanSubmitListings(User seller) {
        requireNotRestricted(seller, "submit listings for review");
    }

    @Transactional(readOnly = true)
    public void requireCanFeature(User seller) {
        requireNotRestricted(seller, "feature listings");
    }

    @Transactional(readOnly = true)
    public void requireCanBuyPlan(User seller) {
        requireNotRestricted(seller, "buy a plan");
    }

    private void requireNotRestricted(User seller, String action) {
        SellerStanding standing = currentStanding(seller);
        if (standing.isRestricted()) {
            throw new StandingException("Your account is " + standing.name().toLowerCase()
                    + " because of strikes for misleading listings, so you can't " + action
                    + " right now. See GET /api/v1/standing/me for details, or contact KejaFy support to appeal.");
        }
    }

    // ---------------------------------------------------------------
    // Issuing and lifting strikes
    // ---------------------------------------------------------------

    /**
     * A strike against the listing's seller for misleading content. Skipped
     * if the listing already has an active strike, so several upheld
     * reports about the same listing count once.
     *
     * @return the new strike, or null if deduplicated
     */
    public SellerStrike strikeForListing(Listing listing, StrikeReason reason, Long reportId,
                                         String notes, User issuedBy) {
        Instant now = Instant.now();
        if (strikeRepository.existsActiveForListing(listing.getId(), now)) {
            log.info("Strike skipped: listingId={} already has an active strike (reason={})",
                    listing.getId(), reason);
            return null;
        }
        return issue(listing.getAgent(), reason, listing.getId(), reportId, notes, issuedBy, now);
    }

    public SellerStrike strikeManually(Long sellerId, String notes, User admin) {
        User seller = userRepository.findById(sellerId)
                .orElseThrow(() -> new StrikeException("No user with id " + sellerId + "."));
        if (seller.getRole() != UserRole.AGENT) {
            throw new StrikeException("Strikes only apply to sellers.");
        }
        return issue(seller, StrikeReason.ADMIN_ISSUED, null, null, notes, admin, Instant.now());
    }

    public SellerStrike lift(Long strikeId, String reason, User admin) {
        SellerStrike strike = strikeRepository.findById(strikeId)
                .orElseThrow(() -> new StrikeException("No strike with id " + strikeId + "."));
        if (strike.getLiftedAt() != null) {
            throw new StrikeException("This strike was already lifted.");
        }
        strike.lift(admin, reason.trim());
        log.info("Strike lifted: strikeId={} sellerId={} adminId={}", strikeId, strike.getSeller().getId(),
                admin.getId());
        recompute(strike.getSeller().getId());
        return strike;
    }

    private SellerStrike issue(User seller, StrikeReason reason, Long listingId, Long reportId,
                               String notes, User issuedBy, Instant now) {
        Instant expires = ZonedDateTime.ofInstant(now, ZoneOffset.UTC)
                .plus(Period.ofMonths(STRIKE_EXPIRY_MONTHS)).toInstant();
        SellerStrike strike = strikeRepository.save(new SellerStrike(seller, reason, listingId, reportId,
                notes == null || notes.isBlank() ? null : notes.trim(), issuedBy, now, expires));
        log.info("Strike issued: sellerId={} reason={} listingId={} reportId={}",
                seller.getId(), reason, listingId, reportId);
        recompute(seller.getId());
        return strike;
    }

    /** Recalculates and stores a seller's standing from their active strikes. */
    public SellerStanding recompute(Long sellerId) {
        SellerStanding standing = standingFor(strikeRepository.countActive(sellerId, Instant.now()));
        SellerStanding previous = userRepository.findSellerStanding(sellerId).orElse(SellerStanding.GOOD);
        if (standing != previous) {
            userRepository.updateSellerStanding(sellerId, standing);
            log.info("Seller standing changed: sellerId={} {} -> {}", sellerId, previous, standing);
        }
        return standing;
    }

    /** Nightly: strikes that passed their 12 months stop counting. */
    @Scheduled(cron = "0 15 3 * * *", zone = "Africa/Nairobi")
    public void recomputeExpired() {
        List<Long> sellers = userRepository.findIdsBySellerStandingIn(EnumSet.of(
                SellerStanding.WARNING, SellerStanding.RESTRICTED, SellerStanding.SUSPENDED));
        for (Long sellerId : sellers) {
            recompute(sellerId);
        }
    }
}
