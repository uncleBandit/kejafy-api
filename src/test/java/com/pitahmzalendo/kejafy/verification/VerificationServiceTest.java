package com.pitahmzalendo.kejafy.verification;

import com.pitahmzalendo.kejafy.listing.entity.Listing;
import com.pitahmzalendo.kejafy.listing.entity.ListingPurpose;
import com.pitahmzalendo.kejafy.listing.entity.PropertyType;
import com.pitahmzalendo.kejafy.listing.entity.VerificationLevel;
import com.pitahmzalendo.kejafy.listing.repository.ListingRepository;
import com.pitahmzalendo.kejafy.standing.entity.StrikeReason;
import com.pitahmzalendo.kejafy.standing.service.StandingService;
import com.pitahmzalendo.kejafy.user.entity.User;
import com.pitahmzalendo.kejafy.verification.dto.VerifyListingRequest;
import com.pitahmzalendo.kejafy.verification.entity.ListingVerificationEvent;
import com.pitahmzalendo.kejafy.verification.entity.VerificationAction;
import com.pitahmzalendo.kejafy.verification.entity.VerificationEvidence;
import com.pitahmzalendo.kejafy.verification.exception.VerificationException;
import com.pitahmzalendo.kejafy.verification.repository.ListingVerificationEventRepository;
import com.pitahmzalendo.kejafy.verification.service.VerificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.pitahmzalendo.kejafy.verification.entity.VerificationEvidence.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class VerificationServiceTest {

    private final ListingRepository listings = mock(ListingRepository.class);
    private final ListingVerificationEventRepository events = mock(ListingVerificationEventRepository.class);
    private final StandingService standing = mock(StandingService.class);
    private final VerificationService service = new VerificationService(listings, events, standing);
    private User admin;
    private Listing listing;

    @BeforeEach
    void setUp() {
        admin = new User();
        ReflectionTestUtils.setField(admin, "id", 1L);
        User seller = new User();
        ReflectionTestUtils.setField(seller, "id", 7L);
        listing = new Listing(seller, "2BR in Kilimani", "Bright", PropertyType.values()[0],
                ListingPurpose.values()[0], BigDecimal.valueOf(50000), 2, 1, "Kilimani, Nairobi",
                new BigDecimal("-1.2921"), new BigDecimal("36.7856"));
        ReflectionTestUtils.setField(listing, "id", 1L);
        listing.publish();
        when(listings.findById(1L)).thenReturn(Optional.of(listing));
        when(events.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void verifyRecordsWhoLevelAndEvidence() {
        service.verify(1L, admin, request(VerificationLevel.DOCUMENTS_CHECKED, Set.of(OWNERSHIP_DOCUMENT),
                List.of("private://verification-evidence/1/deed.pdf"), "Deed matches"));

        assertThat(listing.isVerified()).isTrue();
        assertThat(listing.getVerificationLevel()).isEqualTo(VerificationLevel.DOCUMENTS_CHECKED);
        ListingVerificationEvent event = savedEvent();
        assertThat(event.getAction()).isEqualTo(VerificationAction.VERIFIED);
        assertThat(event.getReviewer()).isSameAs(admin);
        assertThat(event.getEvidence()).containsExactly(OWNERSHIP_DOCUMENT);
        assertThat(event.getDocuments()).containsExactly("private://verification-evidence/1/deed.pdf");
    }

    @Test
    void inspectedRequiresSiteVisit() {
        assertThatThrownBy(() -> service.verify(1L, admin,
                request(VerificationLevel.INSPECTED, Set.of(OWNERSHIP_DOCUMENT), null, null)))
                .isInstanceOf(VerificationException.class)
                .hasMessageContaining("SITE_VISIT");
        assertThat(listing.isVerified()).isFalse();
        verifyNoInteractions(events);
    }

    @Test
    void otherEvidenceNeedsNotes() {
        assertThatThrownBy(() -> service.verify(1L, admin,
                request(VerificationLevel.DOCUMENTS_CHECKED, Set.of(OTHER), null, " ")))
                .isInstanceOf(VerificationException.class);
    }

    @Test
    void onlyPublishedUnflaggedListingsCanBeVerified() {
        listing.archive();
        assertThatThrownBy(() -> service.verify(1L, admin, docsChecked()))
                .isInstanceOf(VerificationException.class);

        listing.publish();
        listing.flagForReview();
        assertThatThrownBy(() -> service.verify(1L, admin, docsChecked()))
                .isInstanceOf(VerificationException.class)
                .hasMessageContaining("reports");
    }

    @Test
    void documentsMustBePrivateEvidenceUploads() {
        assertThatThrownBy(() -> service.verify(1L, admin, request(VerificationLevel.DOCUMENTS_CHECKED,
                Set.of(OWNERSHIP_DOCUMENT), List.of("https://example.com/deed.pdf"), null)))
                .isInstanceOf(VerificationException.class);
        assertThatThrownBy(() -> service.verify(1L, admin, request(VerificationLevel.DOCUMENTS_CHECKED,
                Set.of(OWNERSHIP_DOCUMENT), List.of("private://kyc-document/1/id.jpg"), null)))
                .isInstanceOf(VerificationException.class);
    }

    @Test
    void revokeRecordsReason() {
        listing.verify(VerificationLevel.INSPECTED);

        service.revoke(1L, admin, "  Owner says it was let in May  ", false);

        assertThat(listing.isVerified()).isFalse();
        assertThat(listing.getVerificationLevel()).isNull();
        ListingVerificationEvent event = savedEvent();
        assertThat(event.getAction()).isEqualTo(VerificationAction.REVOKED);
        assertThat(event.getNotes()).isEqualTo("Owner says it was let in May");
        verifyNoInteractions(standing);
    }

    @Test
    void misleadingRevokeStrikesTheSeller() {
        listing.verify(VerificationLevel.DOCUMENTS_CHECKED);

        service.revoke(1L, admin, "Video is of a different building", true);

        assertThat(savedEvent().getNotes()).isEqualTo("Misleading: Video is of a different building");
        verify(standing).strikeForListing(listing, StrikeReason.VERIFICATION_REVOKED_MISLEADING, null,
                "Video is of a different building", admin);
    }

    @Test
    void cannotRevokeUnverifiedListing() {
        assertThatThrownBy(() -> service.revoke(1L, admin, "x", false))
                .isInstanceOf(VerificationException.class);
    }

    @Test
    void upheldReportRevokesVerifiedListing() {
        listing.verify(VerificationLevel.DOCUMENTS_CHECKED);

        service.revokeForUpheldReport(listing, admin, 42L, "Photos were of another house");

        assertThat(listing.isVerified()).isFalse();
        assertThat(savedEvent().getNotes()).isEqualTo("Report #42 upheld: Photos were of another house");
    }

    @Test
    void upheldReportOnUnverifiedListingLogsNothing() {
        service.revokeForUpheldReport(listing, admin, 42L, null);
        verifyNoInteractions(events);
    }

    private ListingVerificationEvent savedEvent() {
        var captor = ArgumentCaptor.forClass(ListingVerificationEvent.class);
        verify(events).save(captor.capture());
        return captor.getValue();
    }

    private static VerifyListingRequest docsChecked() {
        return request(VerificationLevel.DOCUMENTS_CHECKED, Set.of(OWNERSHIP_DOCUMENT), null, null);
    }

    private static VerifyListingRequest request(VerificationLevel level, Set<VerificationEvidence> evidence,
                                                List<String> documents, String notes) {
        return new VerifyListingRequest(level, evidence, documents, notes);
    }
}
