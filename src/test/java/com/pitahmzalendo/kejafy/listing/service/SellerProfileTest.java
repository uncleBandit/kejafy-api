package com.pitahmzalendo.kejafy.listing.service;

import com.pitahmzalendo.kejafy.listing.dto.response.SellerProfileResponse;
import com.pitahmzalendo.kejafy.listing.entity.ListingStatus;
import com.pitahmzalendo.kejafy.listing.exception.ListingNotFoundException;
import com.pitahmzalendo.kejafy.listing.repository.ListingLikeRepository;
import com.pitahmzalendo.kejafy.listing.repository.ListingRepository;
import com.pitahmzalendo.kejafy.user.entity.SellerStanding;
import com.pitahmzalendo.kejafy.user.entity.SellerType;
import com.pitahmzalendo.kejafy.user.entity.User;
import com.pitahmzalendo.kejafy.user.entity.UserRole;
import com.pitahmzalendo.kejafy.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class SellerProfileTest {

    private final ListingRepository listings = mock(ListingRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final ListingFeedService service = new ListingFeedService(listings, mock(ListingLikeRepository.class), users);
    private User seller;

    @BeforeEach
    void setUp() {
        seller = new User();
        ReflectionTestUtils.setField(seller, "id", 9L);
        seller.setFirstName("Amina");
        seller.setLastName("Otieno");
        seller.setAvatarUrl("https://example.test/a.jpg");
        seller.setRole(UserRole.AGENT);
        seller.setSellerType(SellerType.AGENT);
        when(users.findById(9L)).thenReturn(Optional.of(seller));
        when(listings.countPublicBySeller(9L, ListingStatus.PUBLISHED, false)).thenReturn(4L);
        when(listings.countPublicBySeller(9L, ListingStatus.PUBLISHED, true)).thenReturn(1L);
    }

    @Test
    void signedInSeesFullNameAndPhoto() {
        SellerProfileResponse profile = service.getSeller(9L, new User());

        assertThat(profile.name()).isEqualTo("Amina Otieno");
        assertThat(profile.avatarUrl()).isNotNull();
        assertThat(profile.locked()).isFalse();
        assertThat(profile.liveListings()).isEqualTo(4);
        assertThat(profile.verifiedListings()).isEqualTo(1);
    }

    @Test
    void guestSeesFirstNameOnly() {
        SellerProfileResponse profile = service.getSeller(9L, null);

        assertThat(profile.name()).isEqualTo("Amina");
        assertThat(profile.avatarUrl()).isNull();
        assertThat(profile.locked()).isTrue();
    }

    @Test
    void suspendedSellerIsHidden() {
        ReflectionTestUtils.setField(seller, "sellerStanding", SellerStanding.SUSPENDED);

        assertThatThrownBy(() -> service.getSeller(9L, new User())).isInstanceOf(ListingNotFoundException.class);
    }

    @Test
    void customerWithNoListingsHasNoProfile() {
        seller.setRole(UserRole.CUSTOMER);
        seller.setSellerType(null);
        when(listings.countPublicBySeller(9L, ListingStatus.PUBLISHED, false)).thenReturn(0L);

        assertThatThrownBy(() -> service.getSeller(9L, new User())).isInstanceOf(ListingNotFoundException.class);
    }
}
