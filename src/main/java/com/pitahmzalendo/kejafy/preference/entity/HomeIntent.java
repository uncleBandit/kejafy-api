package com.pitahmzalendo.kejafy.preference.entity;

import com.pitahmzalendo.kejafy.listing.entity.ListingPurpose;

/** What the user is looking for. INVEST browses homes for sale, like BUY. */
public enum HomeIntent {
    RENT,
    BUY,
    INVEST;

    /** The listing purpose to search for. */
    public ListingPurpose purpose() {
        return this == RENT ? ListingPurpose.FOR_RENT : ListingPurpose.FOR_SALE;
    }
}
