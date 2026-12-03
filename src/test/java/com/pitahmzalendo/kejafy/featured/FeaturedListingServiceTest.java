package com.pitahmzalendo.kejafy.featured;

import com.pitahmzalendo.kejafy.featured.entity.FeaturedPackage;
import com.pitahmzalendo.kejafy.featured.exception.FeaturedException;
import com.pitahmzalendo.kejafy.featured.repository.FeaturedPackageRepository;
import com.pitahmzalendo.kejafy.featured.service.FeaturedListingService;
import com.pitahmzalendo.kejafy.listing.entity.Listing;
import com.pitahmzalendo.kejafy.listing.entity.ListingPurpose;
import com.pitahmzalendo.kejafy.listing.entity.PropertyType;
import com.pitahmzalendo.kejafy.listing.entity.VerificationLevel;
import com.pitahmzalendo.kejafy.listing.exception.ListingAccessException;
import com.pitahmzalendo.kejafy.listing.repository.ListingRepository;
import com.pitahmzalendo.kejafy.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class FeaturedListingServiceTest {

    private final FeaturedPackageRepository packages = mock(FeaturedPackageRepository.class);
    private final ListingRepository listings = mock(ListingRepository.class);
    private final FeaturedListingService service = new FeaturedListingService(packages, listings,
            mock(com.pitahmzalendo.kejafy.standing.service.StandingService.class));
    private User seller;
    private Listing listing;

    @BeforeEach
    void setUp() {
        seller = new User();
        ReflectionTestUtils.setField(seller, "id", 7L);
        listing = new Listing(seller, "2BR in Kilimani", "Bright", PropertyType.values()[0],
                ListingPurpose.values()[0], BigDecimal.valueOf(50000), 2, 1, "Kilimani, Nairobi",
                new BigDecimal("-1.2921"), new BigDecimal("36.7856"));
        ReflectionTestUtils.setField(listing, "id", 1L);
        when(listings.findById(1L)).thenReturn(Optional.of(listing));

        FeaturedPackage week = new FeaturedPackage("FEATURED_7D");
        week.setName("7 days");
        week.setPrice(BigDecimal.valueOf(500));
        week.setDurationDays(7);
        when(packages.findByCode("FEATURED_7D")).thenReturn(Optional.of(week));
        when(packages.findByCode("GONE")).thenReturn(Optional.empty());
    }

    @Test
    void onlyPublishedListingsCanBeFeatured() {
        assertThatThrownBy(() -> service.requireFeaturable(seller, 1L, "featured_7d"))
                .isInstanceOf(FeaturedException.class)
                .hasMessageContaining("published");
    }

    @Test
    void unverifiedListingsCannotBeFeatured() {
        listing.publish();
        assertThatThrownBy(() -> service.requireFeaturable(seller, 1L, "FEATURED_7D"))
                .isInstanceOf(FeaturedException.class)
                .hasMessageContaining("verified");
    }

    @Test
    void adminCannotFeatureUnverifiedListing() {
        assertThatThrownBy(() -> service.grantFeature(1L, 7))
                .isInstanceOf(FeaturedException.class);
    }

    @Test
    void losingVerificationHidesFeaturedPlacement() {
        listing.verify(VerificationLevel.DOCUMENTS_CHECKED);
        service.applyFeature(1L, 7);
        assertThat(listing.isFeatured()).isTrue();

        listing.unverify();

        assertThat(listing.isFeatured()).isFalse();
        assertThat(listing.hasFeaturedTime()).isTrue();
    }

    @Test
    void ownerCanFeatureVerifiedLiveListing() {
        listing.publish();
        listing.verify(VerificationLevel.DOCUMENTS_CHECKED);
        var order = service.requireFeaturable(seller, 1L, "featured_7d");
        assertThat(order.featuredPackage().getDurationDays()).isEqualTo(7);
    }

    @Test
    void cannotFeatureSomeoneElsesListing() {
        listing.publish();
        listing.verify(VerificationLevel.DOCUMENTS_CHECKED);
        User other = new User();
        ReflectionTestUtils.setField(other, "id", 8L);
        assertThatThrownBy(() -> service.requireFeaturable(other, 1L, "FEATURED_7D"))
                .isInstanceOf(ListingAccessException.class);
    }

    @Test
    void unavailablePackageIsRejected() {
        listing.publish();
        listing.verify(VerificationLevel.DOCUMENTS_CHECKED);
        assertThatThrownBy(() -> service.requireFeaturable(seller, 1L, "GONE"))
                .isInstanceOf(FeaturedException.class);
    }

    @Test
    void featuredTimeStacks() {
        listing.verify(VerificationLevel.DOCUMENTS_CHECKED);
        service.applyFeature(1L, 7);
        assertThat(listing.isFeatured()).isTrue();
        LocalDateTime firstEnd = listing.getFeaturedUntil();

        service.applyFeature(1L, 30);

        assertThat(listing.getFeaturedUntil()).isEqualTo(firstEnd.plusDays(30));
    }

    @Test
    void adminCanRemoveFeature() {
        listing.verify(VerificationLevel.DOCUMENTS_CHECKED);
        service.grantFeature(1L, 7);
        service.removeFeature(1L);
        assertThat(listing.isFeatured()).isFalse();
    }
}
