package com.pitahmzalendo.kejafy.subscription;

import com.pitahmzalendo.kejafy.listing.repository.ListingRepository;
import com.pitahmzalendo.kejafy.subscription.config.SubscriptionProperties;
import com.pitahmzalendo.kejafy.subscription.entity.SellerPlan;
import com.pitahmzalendo.kejafy.subscription.entity.Subscription;
import com.pitahmzalendo.kejafy.subscription.entity.SubscriptionSettings;
import com.pitahmzalendo.kejafy.subscription.entity.SubscriptionStatus;
import com.pitahmzalendo.kejafy.subscription.repository.SellerPlanRepository;
import com.pitahmzalendo.kejafy.subscription.repository.SubscriptionRepository;
import com.pitahmzalendo.kejafy.subscription.repository.SubscriptionSettingsRepository;
import com.pitahmzalendo.kejafy.subscription.service.SubscriptionService;
import com.pitahmzalendo.kejafy.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class SubscriptionServiceTest {

    private final SubscriptionRepository subscriptions = mock(SubscriptionRepository.class);
    private final SellerPlanRepository plans = mock(SellerPlanRepository.class);
    private final SubscriptionSettingsRepository settings = mock(SubscriptionSettingsRepository.class);
    private final ListingRepository listings = mock(ListingRepository.class);
    private final SubscriptionService service = new SubscriptionService(
            subscriptions, plans, settings, listings, new SubscriptionProperties());
    private User seller;

    @BeforeEach
    void setUp() {
        seller = new User();
        ReflectionTestUtils.setField(seller, "id", 7L);
        when(subscriptions.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(plans.findByCode(anyString())).thenReturn(Optional.empty());
        when(plans.existsByCode(anyString())).thenReturn(false);
        plan("STARTER", 10);
        plan("PROFESSIONAL", 30);
        plan("AGENCY", null);
        givenSettings(null, 2);
    }

    @Test
    void freePeriodCapAppliesToEveryoneWhateverTheirPlan() {
        givenSettings(Instant.now().plus(Duration.ofDays(30)), 20, 2);
        givenActive(sub("PROFESSIONAL", Duration.ofDays(10)));
        assertThat(service.listingLimitFor(seller)).isEqualTo(OptionalInt.of(20));
    }

    @Test
    void sellerWithoutPlanGetsFreeLimit() {
        givenActive();
        assertThat(service.listingLimitFor(seller)).isEqualTo(OptionalInt.of(2));
    }

    @Test
    void uncappedFreePeriodIsUnlimited() {
        givenSettings(Instant.now().plus(Duration.ofDays(30)), null, 2);
        givenActive(sub("STARTER", Duration.ofDays(10)));
        assertThat(service.listingLimitFor(seller)).isEmpty();
        assertThat(service.isFreePeriodActive()).isTrue();
    }

    @Test
    void endedFreePeriodEnforcesLimits() {
        givenSettings(Instant.now().minus(Duration.ofMinutes(1)), 20, 3);
        givenActive();
        assertThat(service.listingLimitFor(seller)).isEqualTo(OptionalInt.of(3));
    }

    @Test
    void currentSellerPlanSetsLimit() {
        givenActive(sub("PROFESSIONAL", Duration.ofDays(10)));
        assertThat(service.listingLimitFor(seller)).isEqualTo(OptionalInt.of(30));
    }

    @Test
    void unlimitedPlanHasNoLimit() {
        givenActive(sub("AGENCY", Duration.ofDays(10)));
        assertThat(service.listingLimitFor(seller)).isEmpty();
    }

    @Test
    void retiredSeekerPlanGrantsNothing() {
        givenActive(sub("YEARLY", Duration.ofDays(200)));
        assertThat(service.currentPlan(seller)).isEmpty();
        assertThat(service.listingLimitFor(seller)).isEqualTo(OptionalInt.of(2));
    }

    @Test
    void expiredPlanFallsBackToFreeLimit() {
        givenActive(sub("PROFESSIONAL", Duration.ofDays(-1)));
        assertThat(service.listingLimitFor(seller)).isEqualTo(OptionalInt.of(2));
    }

    @Test
    void renewingExtendsFromExpiryAndSwitchesPlan() {
        Subscription current = sub("STARTER", Duration.ofDays(10));
        Instant oldExpiry = current.getExpiresAt();
        givenActive(current);

        Subscription result = service.activateOrExtend(seller, "PROFESSIONAL", 3);

        assertThat(result).isSameAs(current);
        assertThat(result.getPlanCode()).isEqualTo("PROFESSIONAL");
        assertThat(result.getExpiresAt()).isAfter(oldExpiry.plus(Duration.ofDays(88)));
        verify(subscriptions, never()).save(any());
    }

    @Test
    void legacySeekerPlanIsNotConvertedIntoSellerTime() {
        Subscription legacy = sub("MONTHLY", Duration.ofDays(20));
        givenActive(legacy);

        Subscription result = service.activateOrExtend(seller, "STARTER", 1);

        assertThat(result).isNotSameAs(legacy);
        assertThat(legacy.getPlanCode()).isEqualTo("MONTHLY");
        assertThat(result.getExpiresAt()).isBefore(Instant.now().plus(Duration.ofDays(32)));
    }

    @Test
    void unknownPlanCannotBeActivated() {
        assertThatThrownBy(() -> service.activateOrExtend(seller, "MONTHLY", 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private void plan(String code, Integer limit) {
        SellerPlan p = new SellerPlan(code);
        p.setName(code);
        p.setPrice(BigDecimal.TEN);
        p.setListingLimit(limit);
        when(plans.findByCode(code)).thenReturn(Optional.of(p));
        when(plans.existsByCode(code)).thenReturn(true);
    }

    private void givenSettings(Instant freeUntil, int freeLimit) {
        givenSettings(freeUntil, 20, freeLimit);
    }

    private void givenSettings(Instant freeUntil, Integer freePeriodCap, int freeLimit) {
        when(settings.findById(SubscriptionSettings.SINGLETON_ID))
                .thenReturn(Optional.of(new SubscriptionSettings(freeUntil, freePeriodCap, freeLimit)));
    }

    private void givenActive(Subscription... subs) {
        when(subscriptions.findByUserAndStatusOrderByExpiresAtDesc(seller, SubscriptionStatus.ACTIVE))
                .thenReturn(List.of(subs));
    }

    private Subscription sub(String plan, Duration untilExpiry) {
        Instant now = Instant.now();
        return new Subscription(seller, plan, now.minus(Duration.ofDays(5)), now.plus(untilExpiry));
    }
}
