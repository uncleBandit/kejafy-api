package com.pitahmzalendo.kejafy.listing;

import com.pitahmzalendo.kejafy.listing.entity.Listing;
import com.pitahmzalendo.kejafy.listing.entity.ListingPurpose;
import com.pitahmzalendo.kejafy.listing.entity.ListingStatus;
import com.pitahmzalendo.kejafy.listing.entity.ListingVideo;
import com.pitahmzalendo.kejafy.listing.entity.PropertyType;
import com.pitahmzalendo.kejafy.listing.exception.ListingException;
import com.pitahmzalendo.kejafy.listing.exception.ListingLimitReachedException;
import com.pitahmzalendo.kejafy.listing.repository.ListingRepository;
import com.pitahmzalendo.kejafy.listing.service.ListingService;
import com.pitahmzalendo.kejafy.standing.exception.StandingException;
import com.pitahmzalendo.kejafy.standing.service.StandingService;
import com.pitahmzalendo.kejafy.subscription.service.SubscriptionService;
import com.pitahmzalendo.kejafy.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.OptionalInt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ListingSubmitLimitTest {

    private final ListingRepository listings = mock(ListingRepository.class);
    private final SubscriptionService subscriptions = mock(SubscriptionService.class);
    private final StandingService standing = mock(StandingService.class);
    private final ListingService service = new ListingService(listings, subscriptions, standing);
    private User seller;
    private Listing draft;

    @BeforeEach
    void setUp() {
        seller = new User();
        ReflectionTestUtils.setField(seller, "id", 7L);
        draft = new Listing(seller, "2BR in Kilimani", "Bright", PropertyType.values()[0], ListingPurpose.values()[0],
                BigDecimal.valueOf(50000), 2, 1, "Kilimani, Nairobi",
                new BigDecimal("-1.2921"), new BigDecimal("36.7856"));
        draft.addVideo(new ListingVideo("https://example.test/v.mp4", null, 30, 0));
        when(listings.findById(1L)).thenReturn(Optional.of(draft));
        when(listings.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(subscriptions.listingLimitFor(seller)).thenReturn(OptionalInt.of(2));
    }

    @Test
    void submitBlockedAtLimit() {
        when(subscriptions.activeListingCount(seller)).thenReturn(2L);

        assertThatThrownBy(() -> service.submitForReview(1L, seller))
                .isInstanceOf(ListingLimitReachedException.class)
                .hasMessageContaining("limit of 2");
        assertThat(draft.getStatus()).isEqualTo(ListingStatus.DRAFT);
        verify(listings, never()).save(any());
    }

    @Test
    void freePeriodCapSaysSoInsteadOfAskingToUpgrade() {
        when(subscriptions.activeListingCount(seller)).thenReturn(2L);
        when(subscriptions.isFreePeriodActive()).thenReturn(true);

        assertThatThrownBy(() -> service.submitForReview(1L, seller))
                .isInstanceOf(ListingException.class)
                .isNotInstanceOf(ListingLimitReachedException.class)
                .hasMessageContaining("launch period");
    }

    @Test
    void restrictedSellerCannotSubmit() {
        doThrow(new StandingException("restricted")).when(standing).requireCanSubmitListings(seller);

        assertThatThrownBy(() -> service.submitForReview(1L, seller)).isInstanceOf(StandingException.class);
        verify(listings, never()).save(any());
    }

    @Test
    void submitAllowedWhenUnlimited() {
        when(subscriptions.listingLimitFor(seller)).thenReturn(OptionalInt.empty());
        when(subscriptions.activeListingCount(seller)).thenReturn(500L);

        assertThat(service.submitForReview(1L, seller).getStatus()).isEqualTo(ListingStatus.PENDING_REVIEW);
    }

    @Test
    void submitAllowedUnderLimit() {
        when(subscriptions.activeListingCount(seller)).thenReturn(1L);

        assertThat(service.submitForReview(1L, seller).getStatus()).isEqualTo(ListingStatus.PENDING_REVIEW);
    }
}
