package com.pitahmzalendo.kejafy.verification.exception;

/** A verification or revocation that breaks the rules (wrong status, missing evidence). Mapped to 400. */
public class VerificationException extends RuntimeException {
    public VerificationException(String message) {
        super(message);
    }
}
