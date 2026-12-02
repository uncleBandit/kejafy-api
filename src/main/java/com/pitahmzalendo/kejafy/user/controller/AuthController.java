package com.pitahmzalendo.kejafy.user.controller;


import com.pitahmzalendo.kejafy.config.security.GoogleIdTokenAuthService;
import com.pitahmzalendo.kejafy.config.security.KejafyOidcUser;
import com.pitahmzalendo.kejafy.user.dto.request.GoogleSignInRequest;
import com.pitahmzalendo.kejafy.user.dto.response.AuthUserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * /api/v1/auth/success was removed: OAuth2LoginSuccessHandler now redirects
 * the browser straight to the frontend after login, so this controller no
 * longer needs to be a redirect target. What the frontend actually needs
 * post-redirect is a way to fetch the logged-in user's data (the redirect
 * itself only carries a "new account?" flag) and a way to log out.
 *
 * Both endpoints require authentication via the session cookie set during
 * the OAuth2 login flow — SecurityConfig's anyRequest().authenticated()
 * already enforces that; no extra checks needed here.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth", description = "Current-session identity and logout")
@SecurityRequirement(name = "sessionCookie")
public class AuthController {

    private final GoogleIdTokenAuthService googleIdTokenAuthService;
    private final SecurityContextRepository securityContextRepository =
            new HttpSessionSecurityContextRepository();

    public AuthController(GoogleIdTokenAuthService googleIdTokenAuthService) {
        this.googleIdTokenAuthService = googleIdTokenAuthService;
    }

    @PostMapping("/google")
    @SecurityRequirements
    @Operation(
            summary = "Sign in from the mobile app with a Google ID token",
            description = "The app gets an ID token from Google Sign-In (requested with this " +
                    "backend's web client ID as the server client ID) and posts it here. On success " +
                    "this starts the same session a browser OAuth2 login does: the response sets " +
                    "the session cookie, which the app sends on every later request."
    )
    @ApiResponse(responseCode = "200", description = "Signed in; session cookie set")
    @ApiResponse(responseCode = "401", description = "Invalid or expired ID token, or the account can't be linked")
    public ResponseEntity<AuthUserResponse> signInWithGoogle(
            @Valid @RequestBody GoogleSignInRequest body,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        KejafyOidcUser principal = googleIdTokenAuthService.authenticate(body.idToken());

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new OAuth2AuthenticationToken(
                principal, principal.getAuthorities(), "google"));
        SecurityContextHolder.setContext(context);

        // Session fixation: never promote a session id the client brought
        // with it to an authenticated one.
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        securityContextRepository.saveContext(context, request, response);

        return ResponseEntity.ok(AuthUserResponse.from(principal.getDomainUser()));
    }

    @GetMapping("/me")
    @Operation(
            summary = "Get the currently authenticated user",
            description = "Requires an active session from a completed OAuth2 login " +
                    "(GET /oauth2/authorization/google). Returns 401 if not logged in."
    )
    @ApiResponse(responseCode = "200", description = "The authenticated user")
    @ApiResponse(responseCode = "401", description = "No active session")
    public ResponseEntity<AuthUserResponse> me(@AuthenticationPrincipal KejafyOidcUser principal) {
        return ResponseEntity.ok(AuthUserResponse.from(principal.getDomainUser()));
    }

    @PostMapping("/logout")
    @Operation(summary = "Invalidate the current session")
    @ApiResponse(responseCode = "204", description = "Session invalidated")
    public ResponseEntity<Void> logout(HttpServletRequest request) throws Exception {
        // Invalidates the session and clears the SecurityContext. Using the
        // servlet-level logout() here rather than Spring Security's default
        // /logout endpoint keeps this under our own /api/v1/auth namespace
        // and returns a plain 204 instead of a redirect, which is what a
        // fetch()-based frontend logout button actually wants.
        request.logout();
        return ResponseEntity.noContent().build();
    }
}
