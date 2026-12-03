package com.pitahmzalendo.kejafy.verification.service;

import com.pitahmzalendo.kejafy.listing.entity.Listing;
import com.pitahmzalendo.kejafy.listing.entity.ListingStatus;
import com.pitahmzalendo.kejafy.listing.entity.VerificationLevel;
import com.pitahmzalendo.kejafy.listing.exception.ListingNotFoundException;
import com.pitahmzalendo.kejafy.listing.repository.ListingRepository;
import com.pitahmzalendo.kejafy.standing.entity.StrikeReason;
import com.pitahmzalendo.kejafy.standing.service.StandingService;
import com.pitahmzalendo.kejafy.user.entity.User;
import com.pitahmzalendo.kejafy.verification.dto.VerifyListingRequest;
import com.pitahmzalendo.kejafy.verification.entity.ListingVerificationEvent;
import com.pitahmzalendo.kejafy.verification.entity.VerificationEvidence;
import com.pitahmzalendo.kejafy.verification.exception.VerificationException;
import com.pitahmzalendo.kejafy.verification.repository.ListingVerificationEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * The only way a listing's verified badge changes. Every change writes a
 * ListingVerificationEvent saying who did it, when, at what level and on
 * what evidence, so the badge can always be traced back to a decision.
 *
 * Trust rules enforced here:
 *  - verification is an admin judgement and is never sold (featuring and
 *    plans have no path in here);
 *  - only live listings (PUBLISHED, not flagged) can be verified. Sellers
 *    can only edit DRAFT/REJECTED listings, so a verified listing can't be
 *    changed after the check;
 *  - every verification names its evidence; INSPECTED means a site visit;
 *  - every revocation has a reason, and an upheld report against a
 *    verified listing revokes it automatically;
 *  - a revocation marked misleading gives the seller a strike.
 */
@Service
@Transactional
public class VerificationService {

    private static final Logger log = LoggerFactory.getLogger(VerificationService.class);

    public static final String DOCUMENT_PREFIX = "private://verification-evidence/";

    private final ListingRepository listingRepository;
    private final ListingVerificationEventRepository eventRepository;
    private final StandingService standingService;

    public VerificationService(ListingRepository listingRepository,
                               ListingVerificationEventRepository eventRepository,
                               StandingService standingService) {
        this.listingRepository = listingRepository;
        this.eventRepository = eventRepository;
        this.standingService = standingService;
    }

    public Listing verify(Long listingId, User reviewer, VerifyListingRequest request) {
        Listing listing = requireListing(listingId);
        if (listing.getStatus() != ListingStatus.PUBLISHED) {
            throw new VerificationException("Only published listings can be verified; this one is "
                    + listing.getStatus() + ".");
        }
        if (listing.isFlaggedForReview()) {
            throw new VerificationException("This listing is flagged by reports. Resolve its reports before verifying it.");
        }

        var evidence = request.evidence();
        String notes = blankToNull(request.notes());
        if (request.level() == VerificationLevel.INSPECTED && !evidence.contains(VerificationEvidence.SITE_VISIT)) {
            throw new VerificationException("INSPECTED requires SITE_VISIT evidence.");
        }
        if (evidence.contains(VerificationEvidence.OTHER) && notes == null) {
            throw new VerificationException("Describe the OTHER evidence in notes.");
        }
        List<String> documents = request.documents() == null ? List.of() : request.documents();
        for (String doc : documents) {
            if (!doc.startsWith(DOCUMENT_PREFIX) || doc.contains("..")) {
                throw new VerificationException("Documents must be VERIFICATION_EVIDENCE uploads ("
                        + DOCUMENT_PREFIX + "...).");
            }
        }

        listing.verify(request.level());
        eventRepository.save(ListingVerificationEvent.verified(
                listing, request.level(), evidence, documents, notes, reviewer));
        log.info("Listing verified: listingId={} level={} evidence={} reviewerId={}",
                listingId, request.level(), evidence, reviewer.getId());
        return listing;
    }

    /**
     * misleading=true also gives the seller a strike (StandingService);
     * use it only when the listing misrepresented the property.
     */
    public Listing revoke(Long listingId, User reviewer, String reason, boolean misleading) {
        Listing listing = requireListing(listingId);
        if (!listing.isVerified()) {
            throw new VerificationException("This listing isn't verified.");
        }
        String trimmed = reason.trim();
        revokeInternal(listing, reviewer, misleading ? "Misleading: " + trimmed : trimmed);
        if (misleading) {
            standingService.strikeForListing(listing, StrikeReason.VERIFICATION_REVOKED_MISLEADING, null,
                    trimmed, reviewer);
        }
        return listing;
    }

    /**
     * Called by ReportService when an admin upholds (ACTION_TAKEN) a report
     * against a listing: a badge that a confirmed report contradicts can't
     * stay up. Does nothing if the listing isn't verified.
     */
    public void revokeForUpheldReport(Listing listing, User reviewer, Long reportId, String resolutionNotes) {
        if (!listing.isVerified()) {
            return;
        }
        String reason = "Report #" + reportId + " upheld"
                + (resolutionNotes == null || resolutionNotes.isBlank() ? "." : ": " + resolutionNotes.trim());
        revokeInternal(listing, reviewer, reason);
    }

    @Transactional(readOnly = true)
    public List<ListingVerificationEvent> history(Long listingId) {
        return eventRepository.findByListingOrderByCreatedAtDescIdDesc(requireListing(listingId));
    }

    private void revokeInternal(Listing listing, User reviewer, String reason) {
        listing.unverify();
        eventRepository.save(ListingVerificationEvent.revoked(listing, reason, reviewer));
        log.info("Listing verification revoked: listingId={} reviewerId={} reason={}",
                listing.getId(), reviewer != null ? reviewer.getId() : null, reason);
    }

    private Listing requireListing(Long listingId) {
        return listingRepository.findById(listingId)
                .orElseThrow(() -> new ListingNotFoundException("Listing not found."));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
