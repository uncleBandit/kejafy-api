package com.pitahmzalendo.kejafy.featured.exception;

/** No featured package with the given code. Mapped to 404. */
public class FeaturedPackageNotFoundException extends RuntimeException {
    public FeaturedPackageNotFoundException(String code) {
        super("No featured package with code " + code + ".");
    }
}
