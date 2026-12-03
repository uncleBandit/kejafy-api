package com.pitahmzalendo.kejafy.listing.dto.response;

import com.pitahmzalendo.kejafy.user.entity.SellerType;
import com.pitahmzalendo.kejafy.user.entity.User;

import java.time.LocalDate;

/**
 * A seller's public profile (GET /api/v1/feed/sellers/{id}). Every seller
 * passed the same ID check to get the AGENT role, so there's no separate
 * "verified seller" flag; verifiedListings counts the listings KejaFy
 * itself checked.
 *
 * Gated like the feed: a signed-out guest sees the first name only and no
 * photo; any signed-in user gets the full name and photo. Contact details
 * never appear here — buyers reach a seller through a listing's chat.
 */
public record SellerProfileResponse(
        Long id,
        String name,
        String avatarUrl,
        SellerType sellerType,
        LocalDate memberSince,
        long liveListings,
        long verifiedListings,
        boolean locked
) {
    public static SellerProfileResponse of(User seller, boolean unlocked, long liveListings, long verifiedListings) {
        return new SellerProfileResponse(
                seller.getId(),
                unlocked ? fullName(seller) : seller.getFirstName(),
                unlocked ? seller.getAvatarUrl() : null,
                seller.getSellerType(),
                seller.getCreatedAt() != null ? seller.getCreatedAt().toLocalDate() : null,
                liveListings,
                verifiedListings,
                !unlocked
        );
    }

    static String fullName(User user) {
        String last = user.getLastName();
        return (last == null || last.isBlank()) ? user.getFirstName() : user.getFirstName() + " " + last;
    }
}
