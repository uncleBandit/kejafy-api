package com.pitahmzalendo.kejafy.standing.exception;

/** A rejected strike operation (unknown strike, not a seller). Mapped to 400. */
public class StrikeException extends RuntimeException {
    public StrikeException(String message) {
        super(message);
    }
}
