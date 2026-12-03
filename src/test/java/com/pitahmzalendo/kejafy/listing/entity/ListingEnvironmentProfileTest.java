package com.pitahmzalendo.kejafy.listing.entity;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class ListingEnvironmentProfileTest {

    /** What Hibernate hands back for a listing that was never scored. */
    @Test
    void unscoredListingLoadedWithNullProfileCanStillBeScored() {
        Listing listing = new Listing();
        ReflectionTestUtils.setField(listing, "environmentProfile", null);

        listing.getEnvironmentProfile().applyUpdate(1, 3, 5, 5, 5, 4, EnvironmentSource.AGENT_SELF_REPORTED);

        assertThat(listing.getEnvironmentProfile().getFloodRiskLevel()).isEqualTo(3);
        assertThat(listing.getEnvironmentProfile().isEmpty()).isFalse();
    }
}
