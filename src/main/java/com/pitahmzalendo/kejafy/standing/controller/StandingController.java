package com.pitahmzalendo.kejafy.standing.controller;

import com.pitahmzalendo.kejafy.config.security.KejafyOidcUser;
import com.pitahmzalendo.kejafy.standing.dto.SellerStandingResponse;
import com.pitahmzalendo.kejafy.standing.service.StandingViews;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/standing")
@Tag(name = "Account Standing", description = "A seller's strikes and what they currently block")
@SecurityRequirement(name = "sessionCookie")
public class StandingController {

    private final StandingViews standingViews;

    public StandingController(StandingViews standingViews) {
        this.standingViews = standingViews;
    }

    @GetMapping("/me")
    @Operation(
            summary = "The caller's account standing and strike record",
            description = "1 active strike = WARNING, 2 = RESTRICTED (no new submissions, featuring or plan "
                    + "purchases), 3+ = SUSPENDED (also hides your listings). Strikes expire after 12 months."
    )
    public ResponseEntity<SellerStandingResponse> getMine(@AuthenticationPrincipal KejafyOidcUser principal) {
        return ResponseEntity.ok(standingViews.forSeller(principal.getDomainUser().getId()));
    }
}
