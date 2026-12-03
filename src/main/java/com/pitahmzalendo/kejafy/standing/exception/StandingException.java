package com.pitahmzalendo.kejafy.standing.exception;

/** The seller's account standing blocks this action. Mapped to 403. */
public class StandingException extends RuntimeException {
    public StandingException(String message) {
        super(message);
    }
}
