package com.pitahmzalendo.kejafy.featured.exception;

/** A rejected featured-package change or feature request. Mapped to 400. */
public class FeaturedException extends RuntimeException {
    public FeaturedException(String message) {
        super(message);
    }
}
