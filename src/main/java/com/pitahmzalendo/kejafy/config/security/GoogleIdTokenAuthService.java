package com.pitahmzalendo.kejafy.config.security;

import com.pitahmzalendo.kejafy.user.entity.AuthProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/**
 * Verifies a Google ID token sent by the mobile app and turns it into the
 * same KejafyOidcUser principal a browser OAuth2 login produces, so every
 * controller's @AuthenticationPrincipal works unchanged for app users.
 *
 * The app must request the token with this backend's *web* client ID as
 * its server client ID — that's what lands in the token's "aud" claim and
 * what's checked here. Tokens minted for any other client are rejected.
 *
 * The decoder is deliberately not a @Bean: exposing a JwtDecoder bean
 * would invite Spring Boot's resource-server auto-configuration to treat
 * Google tokens as bearer credentials on every endpoint.
 */
@Service
public class GoogleIdTokenAuthService {

    private static final String GOOGLE_JWK_SET_URI = "https://www.googleapis.com/oauth2/v3/certs";
    private static final Set<String> GOOGLE_ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");

    private final JwtDecoder decoder;
    private final CustomOidcUserService customOidcUserService;

    public GoogleIdTokenAuthService(
            @Value("${spring.security.oauth2.client.registration.google.client-id}") String googleClientId,
            CustomOidcUserService customOidcUserService
    ) {
        NimbusJwtDecoder nimbus = NimbusJwtDecoder.withJwkSetUri(GOOGLE_JWK_SET_URI).build();
        nimbus.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefault(), // expiry / not-before
                new JwtClaimValidator<String>("iss", GOOGLE_ISSUERS::contains),
                new JwtClaimValidator<List<String>>("aud", aud -> aud != null && aud.contains(googleClientId))
        ));
        this.decoder = nimbus;
        this.customOidcUserService = customOidcUserService;
    }

    public KejafyOidcUser authenticate(String idToken) {
        Jwt jwt;
        try {
            jwt = decoder.decode(idToken);
        } catch (JwtException e) {
            throw new BadCredentialsException("Invalid or expired Google ID token", e);
        }

        OidcIdToken oidcIdToken = new OidcIdToken(
                jwt.getTokenValue(), jwt.getIssuedAt(), jwt.getExpiresAt(), jwt.getClaims());
        // Authorities here are placeholders; KejafyOidcUser reports the
        // user's KejaFy role instead.
        DefaultOidcUser oidcUser = new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("OIDC_USER")), oidcIdToken);

        return customOidcUserService.toKejafyUser(oidcUser, AuthProvider.GOOGLE);
    }
}
