package com.pitahmzalendo.kejafy.standing.entity;

/**
 * Why a seller got a strike. Ordinary moderation (a rejected submission,
 * a blurry video) is never a strike: strikes are for misleading content.
 */
public enum StrikeReason {
    /** An admin upheld (ACTION_TAKEN) a report against one of the seller's listings. */
    UPHELD_LISTING_REPORT,
    /** An admin removed a listing's verification because it was misleading. */
    VERIFICATION_REVOKED_MISLEADING,
    /** Issued directly by an admin, e.g. after an upheld report against the seller themselves. */
    ADMIN_ISSUED
}
