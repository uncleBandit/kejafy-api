package com.pitahmzalendo.kejafy.preference.controller;

import com.pitahmzalendo.kejafy.preference.dto.HomePreferencesResponse;
import com.pitahmzalendo.kejafy.preference.dto.UpdateHomePreferencesRequest;
import com.pitahmzalendo.kejafy.preference.service.HomePreferencesService;
import com.pitahmzalendo.kejafy.config.security.KejafyOidcUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me/preferences")
@Tag(name = "Home Preferences", description = "What the user is looking for: area, type, budget")
@SecurityRequirement(name = "sessionCookie")
public class HomePreferencesController {

    private final HomePreferencesService service;

    public HomePreferencesController(HomePreferencesService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "The caller's home preferences", description = "saved=false when none have been set yet.")
    @ApiResponse(responseCode = "200", description = "The preferences (possibly empty)")
    @ApiResponse(responseCode = "401", description = "No active session")
    public ResponseEntity<HomePreferencesResponse> get(@AuthenticationPrincipal KejafyOidcUser principal) {
        return ResponseEntity.ok(service.get(principal.getDomainUser()));
    }

    @PutMapping
    @Operation(
            summary = "Replace the caller's home preferences",
            description = "Full replace: a null or omitted field clears that preference."
    )
    @ApiResponse(responseCode = "200", description = "The saved preferences")
    @ApiResponse(responseCode = "400", description = "Validation failed, e.g. minPrice above maxPrice")
    @ApiResponse(responseCode = "401", description = "No active session")
    public ResponseEntity<HomePreferencesResponse> replace(
            @AuthenticationPrincipal KejafyOidcUser principal,
            @Valid @RequestBody UpdateHomePreferencesRequest request
    ) {
        return ResponseEntity.ok(service.replace(principal.getDomainUser(), request));
    }
}
