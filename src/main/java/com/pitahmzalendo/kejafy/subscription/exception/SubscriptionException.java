package com.pitahmzalendo.kejafy.subscription.exception;

/** A rejected plan or settings change (bad input, duplicate code). Mapped to 400. */
public class SubscriptionException extends RuntimeException {
    public SubscriptionException(String message) {
        super(message);
    }
}
