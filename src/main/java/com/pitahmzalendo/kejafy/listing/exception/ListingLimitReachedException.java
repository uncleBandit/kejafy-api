package com.pitahmzalendo.kejafy.listing.exception;

/**
 * The seller already has as many PUBLISHED + PENDING_REVIEW listings as
 * their plan allows. Mapped to 402 Payment Required (not the generic 400
 * of ListingException) so the app can tell this apart and offer an
 * upgrade instead of just showing an error.
 */
public class ListingLimitReachedException extends ListingException {

    private final int limit;

    public ListingLimitReachedException(int limit) {
        super("You've reached your plan's limit of " + limit + " active listing" + (limit == 1 ? "" : "s")
                + ". Upgrade your plan or archive a listing to submit another.");
        this.limit = limit;
    }

    public int getLimit() {
        return limit;
    }
}
