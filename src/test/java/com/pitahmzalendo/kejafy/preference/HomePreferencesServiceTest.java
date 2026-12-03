package com.pitahmzalendo.kejafy.preference;

import com.pitahmzalendo.kejafy.listing.entity.PropertyType;
import com.pitahmzalendo.kejafy.preference.dto.HomePreferencesResponse;
import com.pitahmzalendo.kejafy.preference.dto.UpdateHomePreferencesRequest;
import com.pitahmzalendo.kejafy.preference.entity.HomeIntent;
import com.pitahmzalendo.kejafy.preference.entity.HomePreferences;
import com.pitahmzalendo.kejafy.preference.repository.HomePreferencesRepository;
import com.pitahmzalendo.kejafy.preference.service.HomePreferencesService;
import com.pitahmzalendo.kejafy.user.entity.User;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class HomePreferencesServiceTest {

    private final HomePreferencesRepository repository = mock(HomePreferencesRepository.class);
    private final HomePreferencesService service = new HomePreferencesService(repository);
    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        ReflectionTestUtils.setField(user, "id", 5L);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void emptyWhenNeverSaved() {
        when(repository.findByUserId(5L)).thenReturn(Optional.empty());

        HomePreferencesResponse result = service.get(user);

        assertThat(result.saved()).isFalse();
        assertThat(result.propertyTypes()).isEmpty();
    }

    @Test
    void createsOnFirstSaveAndTrimsArea() {
        when(repository.findByUserId(5L)).thenReturn(Optional.empty());

        HomePreferencesResponse result = service.replace(user, new UpdateHomePreferencesRequest(
                HomeIntent.RENT, "  Kilimani ", Set.of(PropertyType.APARTMENT),
                BigDecimal.valueOf(20000), BigDecimal.valueOf(60000), 2, true));

        assertThat(result.saved()).isTrue();
        assertThat(result.neighbourhood()).isEqualTo("Kilimani");
        assertThat(result.propertyTypes()).containsExactly(PropertyType.APARTMENT);
        assertThat(result.notificationsEnabled()).isTrue();
        assertThat(result.updatedAt()).isNotNull();
        verify(repository).save(any(HomePreferences.class));
    }

    @Test
    void replaceClearsOmittedFields() {
        HomePreferences existing = new HomePreferences(user);
        existing.replace(HomeIntent.BUY, "Karen", Set.of(PropertyType.HOUSE), BigDecimal.ONE, BigDecimal.TEN, 3, true,
                java.time.Instant.now());
        when(repository.findByUserId(5L)).thenReturn(Optional.of(existing));

        HomePreferencesResponse result = service.replace(user,
                new UpdateHomePreferencesRequest(HomeIntent.RENT, " ", null, null, null, null, null));

        assertThat(result.intent()).isEqualTo(HomeIntent.RENT);
        assertThat(result.neighbourhood()).isNull();
        assertThat(result.propertyTypes()).isEmpty();
        assertThat(result.minPrice()).isNull();
        assertThat(result.minBedrooms()).isNull();
        assertThat(result.notificationsEnabled()).isFalse();
    }

    @Test
    void rejectsInvertedPriceRange() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        var request = new UpdateHomePreferencesRequest(null, null, null,
                BigDecimal.valueOf(90000), BigDecimal.valueOf(10000), null, null);

        assertThat(validator.validate(request))
                .extracting(v -> v.getMessage())
                .contains("minPrice must not be more than maxPrice");
    }

    @Test
    void investSearchesHomesForSale() {
        assertThat(HomeIntent.INVEST.purpose().name()).isEqualTo("FOR_SALE");
        assertThat(HomeIntent.RENT.purpose().name()).isEqualTo("FOR_RENT");
    }
}
