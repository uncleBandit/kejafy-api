package com.pitahmzalendo.kejafy.subscription.exception;

/** No seller plan with the given code. Mapped to 404. */
public class PlanNotFoundException extends RuntimeException {
    public PlanNotFoundException(String code) {
        super("No plan with code " + code + ".");
    }
}
