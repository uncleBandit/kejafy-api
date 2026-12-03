package com.pitahmzalendo.kejafy.config.shared;

import com.pitahmzalendo.kejafy.agent.exception.AgentApplicationException;
import com.pitahmzalendo.kejafy.agent.exception.AgentApplicationNotFoundException;
import com.pitahmzalendo.kejafy.chat.exception.ChatAccessException;
import com.pitahmzalendo.kejafy.chat.exception.ChatException;
import com.pitahmzalendo.kejafy.chat.exception.ChatNotFoundException;
import com.pitahmzalendo.kejafy.featured.exception.FeaturedException;
import com.pitahmzalendo.kejafy.featured.exception.FeaturedPackageNotFoundException;
import com.pitahmzalendo.kejafy.listing.exception.CommentAccessException;
import com.pitahmzalendo.kejafy.listing.exception.CommentException;
import com.pitahmzalendo.kejafy.listing.exception.CommentNotFoundException;
import com.pitahmzalendo.kejafy.listing.exception.ListingAccessException;
import com.pitahmzalendo.kejafy.listing.exception.ListingException;
import com.pitahmzalendo.kejafy.listing.exception.ListingLimitReachedException;
import com.pitahmzalendo.kejafy.listing.exception.ListingNotFoundException;
import com.pitahmzalendo.kejafy.payment.exception.PaymentException;
import com.pitahmzalendo.kejafy.payment.exception.PaymentNotFoundException;
import com.pitahmzalendo.kejafy.payment.exception.PaymentProviderException;
import com.pitahmzalendo.kejafy.standing.exception.StandingException;
import com.pitahmzalendo.kejafy.standing.exception.StrikeException;
import com.pitahmzalendo.kejafy.subscription.exception.PlanNotFoundException;
import com.pitahmzalendo.kejafy.subscription.exception.SubscriptionException;
import com.pitahmzalendo.kejafy.upload.exception.StorageNotConfiguredException;
import com.pitahmzalendo.kejafy.verification.exception.VerificationException;
import com.pitahmzalendo.kejafy.upload.exception.UploadException;
import com.pitahmzalendo.kejafy.user.exception.AccountLinkingException;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.HashMap;
import java.util.Map;

/**
 * Single place that turns thrown exceptions into the JSON error shape
 * clients can rely on (see ApiErrorResponse) — same
 * timestamp/status/error/message fields RestAuthenticationEntryPoint
 * already writes by hand for 401s, so a client never has to branch on
 * "was this a 401 or something else" to find the message.
 *
 * Add a case here whenever a new domain exception is introduced, rather
 * than letting it fall through to Spring's default (which would return
 * a bare 500 for anything not explicitly mapped).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // --- 400s: request was understood but rejected by domain rules ---

    @ExceptionHandler({AgentApplicationException.class, ListingException.class,
            CommentException.class, ChatException.class, PaymentException.class,
            SubscriptionException.class, FeaturedException.class, VerificationException.class,
            StrikeException.class})
    public ResponseEntity<ApiErrorResponse> handleBadRequest(RuntimeException ex) {
        return ResponseEntity.badRequest()
                .body(ApiErrorResponse.of(400, "Bad Request", ex.getMessage()));
    }

    // --- 404: more specific than the 400 case above — Spring resolves to
    // whichever @ExceptionHandler is closest in the thrown exception's
    // hierarchy, so these subtypes win over handleBadRequest even though
    // it also matches their supertypes. ---

    @ExceptionHandler({ListingNotFoundException.class, AgentApplicationNotFoundException.class,
            CommentNotFoundException.class, ChatNotFoundException.class, PaymentNotFoundException.class,
            PlanNotFoundException.class, FeaturedPackageNotFoundException.class})
    public ResponseEntity<ApiErrorResponse> handleNotFound(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiErrorResponse.of(404, "Not Found", ex.getMessage()));
    }

    // --- 404: no controller or static resource for this path at all
    // (typos, disabled Swagger in prod, bots probing /wp-login.php).
    // Without this, the Exception.class fallback below would turn every
    // unknown URL into a logged 500. ---

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNoResource(NoResourceFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiErrorResponse.of(404, "Not Found", "No such endpoint: /" + ex.getResourcePath()));
    }

    // --- 502: our request was fine, but the payment provider (Daraja/
    // Stripe) rejected it or couldn't be reached. ---

    // --- 402: seller is at their plan's listing limit; app offers an upgrade ---
    @ExceptionHandler(ListingLimitReachedException.class)
    public ResponseEntity<ApiErrorResponse> handleListingLimitReached(ListingLimitReachedException ex) {
        return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED)
                .body(ApiErrorResponse.of(402, "Payment Required", ex.getMessage()));
    }

    @ExceptionHandler(PaymentProviderException.class)
    public ResponseEntity<ApiErrorResponse> handlePaymentProviderError(PaymentProviderException ex) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(ApiErrorResponse.of(502, "Bad Gateway", ex.getMessage()));
    }

    @ExceptionHandler(AccountLinkingException.class)
    public ResponseEntity<ApiErrorResponse> handleAccountLinking(AccountLinkingException ex) {
        // 409: the request is well-formed, but conflicts with an existing
        // account/email — not a validation failure on the payload itself.
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiErrorResponse.of(409, "Conflict", ex.getMessage()));
    }

    @ExceptionHandler(UploadException.class)
    public ResponseEntity<ApiErrorResponse> handleUpload(UploadException ex) {
        return ResponseEntity.badRequest().body(ApiErrorResponse.of(400, "Bad Request", ex.getMessage()));
    }

    @ExceptionHandler(StorageNotConfiguredException.class)
    public ResponseEntity<ApiErrorResponse> handleStorageNotConfigured(StorageNotConfiguredException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiErrorResponse.of(503, "Service Unavailable", ex.getMessage()));
    }

    // --- 401: sign-in attempts that fail inside a controller ---

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiErrorResponse> handleAuthentication(AuthenticationException ex) {
        // Thrown by POST /api/v1/auth/google for a bad/expired ID token or a
        // signup rule failure (e.g. account linking). Requests that simply
        // lack a session never get here — RestAuthenticationEntryPoint
        // answers those before the controller runs.
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiErrorResponse.of(401, "Unauthorized", ex.getMessage()));
    }

    // --- 403: authenticated, but not allowed to touch this resource ---

    @ExceptionHandler({ListingAccessException.class, CommentAccessException.class, StandingException.class,
            ChatAccessException.class, AccessDeniedException.class})
    public ResponseEntity<ApiErrorResponse> handleForbidden(RuntimeException ex) {
        String message = ex instanceof AccessDeniedException
                ? "You do not have permission to perform this action."
                : ex.getMessage();
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiErrorResponse.of(403, "Forbidden", message));
    }

    // --- 400: @Valid-annotated request bodies (CreateListingRequest, AgentApplicationRequest, etc) ---

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fieldErrors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(fieldError ->
                fieldErrors.put(fieldError.getField(),
                        fieldError.getDefaultMessage() != null
                                ? fieldError.getDefaultMessage()
                                : "invalid value"));

        return ResponseEntity.badRequest().body(ApiErrorResponse.ofValidation(
                400, "Validation Failed", "One or more fields failed validation.", fieldErrors));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
        Map<String, String> fieldErrors = new HashMap<>();
        ex.getConstraintViolations().forEach(violation ->
                fieldErrors.put(violation.getPropertyPath().toString(), violation.getMessage()));

        return ResponseEntity.badRequest().body(ApiErrorResponse.ofValidation(
                400, "Validation Failed", "One or more fields failed validation.", fieldErrors));
    }

    // --- fallback: anything not explicitly mapped above ---

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex) {
        log.error("Unhandled exception reached GlobalExceptionHandler", ex);
        return ResponseEntity.internalServerError().body(ApiErrorResponse.of(
                500, "Internal Server Error", "Something went wrong. Please try again."));
    }
}