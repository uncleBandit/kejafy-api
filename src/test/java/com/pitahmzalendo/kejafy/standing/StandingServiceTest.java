package com.pitahmzalendo.kejafy.standing;

import com.pitahmzalendo.kejafy.listing.entity.Listing;
import com.pitahmzalendo.kejafy.listing.entity.ListingPurpose;
import com.pitahmzalendo.kejafy.listing.entity.PropertyType;
import com.pitahmzalendo.kejafy.standing.entity.SellerStrike;
import com.pitahmzalendo.kejafy.standing.entity.StrikeReason;
import com.pitahmzalendo.kejafy.standing.exception.StandingException;
import com.pitahmzalendo.kejafy.standing.exception.StrikeException;
import com.pitahmzalendo.kejafy.standing.repository.SellerStrikeRepository;
import com.pitahmzalendo.kejafy.standing.service.StandingService;
import com.pitahmzalendo.kejafy.user.entity.SellerStanding;
import com.pitahmzalendo.kejafy.user.entity.User;
import com.pitahmzalendo.kejafy.user.entity.UserRole;
import com.pitahmzalendo.kejafy.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class StandingServiceTest {

    private final SellerStrikeRepository strikes = mock(SellerStrikeRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final StandingService service = new StandingService(strikes, users);
    private User seller;
    private User admin;
    private Listing listing;

    @BeforeEach
    void setUp() {
        seller = new User();
        ReflectionTestUtils.setField(seller, "id", 7L);
        seller.setRole(UserRole.AGENT);
        admin = new User();
        ReflectionTestUtils.setField(admin, "id", 1L);
        listing = new Listing(seller, "2BR", "Bright", PropertyType.values()[0], ListingPurpose.values()[0],
                BigDecimal.valueOf(50000), 2, 1, "Kilimani", new BigDecimal("-1.29"), new BigDecimal("36.78"));
        ReflectionTestUtils.setField(listing, "id", 3L);
        when(strikes.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(users.findSellerStanding(7L)).thenReturn(Optional.empty());
    }

    @Test
    void thresholds() {
        assertThat(StandingService.standingFor(0)).isEqualTo(SellerStanding.GOOD);
        assertThat(StandingService.standingFor(1)).isEqualTo(SellerStanding.WARNING);
        assertThat(StandingService.standingFor(2)).isEqualTo(SellerStanding.RESTRICTED);
        assertThat(StandingService.standingFor(3)).isEqualTo(SellerStanding.SUSPENDED);
        assertThat(StandingService.standingFor(5)).isEqualTo(SellerStanding.SUSPENDED);
    }

    @Test
    void strikeUpdatesStoredStanding() {
        when(strikes.existsActiveForListing(eq(3L), any())).thenReturn(false);
        when(strikes.countActive(eq(7L), any())).thenReturn(2L);

        SellerStrike strike = service.strikeForListing(listing, StrikeReason.UPHELD_LISTING_REPORT, 9L,
                "Photos were of another house", admin);

        assertThat(strike.getSeller()).isSameAs(seller);
        assertThat(strike.getExpiresAt()).isAfter(Instant.now().plus(Duration.ofDays(360)));
        verify(users).updateSellerStanding(7L, SellerStanding.RESTRICTED);
    }

    @Test
    void oneIncidentIsOneStrike() {
        when(strikes.existsActiveForListing(eq(3L), any())).thenReturn(true);

        assertThat(service.strikeForListing(listing, StrikeReason.UPHELD_LISTING_REPORT, 10L, null, admin)).isNull();
        verify(strikes, never()).save(any());
        verify(users, never()).updateSellerStanding(anyLong(), any());
    }

    @Test
    void liftingRecalculatesStanding() {
        SellerStrike strike = new SellerStrike(seller, StrikeReason.ADMIN_ISSUED, null, null, "x", admin,
                Instant.now(), Instant.now().plus(Duration.ofDays(365)));
        when(strikes.findById(5L)).thenReturn(Optional.of(strike));
        when(users.findSellerStanding(7L)).thenReturn(Optional.of(SellerStanding.WARNING));
        when(strikes.countActive(eq(7L), any())).thenReturn(0L);

        service.lift(5L, " Appeal accepted ", admin);

        assertThat(strike.isActive(Instant.now())).isFalse();
        assertThat(strike.getLiftReason()).isEqualTo("Appeal accepted");
        verify(users).updateSellerStanding(7L, SellerStanding.GOOD);
        assertThatThrownBy(() -> service.lift(5L, "again", admin)).isInstanceOf(StrikeException.class);
    }

    @Test
    void restrictedAndSuspendedSellersAreBlocked() {
        when(users.findSellerStanding(7L)).thenReturn(Optional.of(SellerStanding.WARNING));
        service.requireCanSubmitListings(seller);

        when(users.findSellerStanding(7L)).thenReturn(Optional.of(SellerStanding.RESTRICTED));
        assertThatThrownBy(() -> service.requireCanSubmitListings(seller)).isInstanceOf(StandingException.class);
        assertThatThrownBy(() -> service.requireCanFeature(seller)).isInstanceOf(StandingException.class);

        when(users.findSellerStanding(7L)).thenReturn(Optional.of(SellerStanding.SUSPENDED));
        assertThatThrownBy(() -> service.requireCanBuyPlan(seller)).isInstanceOf(StandingException.class);
    }

    @Test
    void manualStrikesOnlyForSellers() {
        User customer = new User();
        customer.setRole(UserRole.CUSTOMER);
        when(users.findById(8L)).thenReturn(Optional.of(customer));
        assertThatThrownBy(() -> service.strikeManually(8L, "x", admin)).isInstanceOf(StrikeException.class);
    }
}
