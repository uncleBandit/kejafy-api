package com.pitahmzalendo.kejafy.standing.controller;

import com.pitahmzalendo.kejafy.config.security.KejafyOidcUser;
import com.pitahmzalendo.kejafy.standing.dto.IssueStrikeRequest;
import com.pitahmzalendo.kejafy.standing.dto.LiftStrikeRequest;
import com.pitahmzalendo.kejafy.standing.dto.SellerStandingResponse;
import com.pitahmzalendo.kejafy.standing.service.StandingService;
import com.pitahmzalendo.kejafy.standing.service.StandingViews;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/standing")
@Tag(name = "Admin: Account Standing", description = "Seller strikes: view, issue, lift")
@SecurityRequirement(name = "sessionCookie")
@PreAuthorize("hasRole('ADMIN')")
public class AdminStandingController {

    private final StandingService standingService;
    private final StandingViews standingViews;

    public AdminStandingController(StandingService standingService, StandingViews standingViews) {
        this.standingService = standingService;
        this.standingViews = standingViews;
    }

    @GetMapping("/sellers/{sellerId}")
    @Operation(summary = "A seller's standing and full strike record")
    public ResponseEntity<SellerStandingResponse> getSeller(@PathVariable Long sellerId) {
        return ResponseEntity.ok(standingViews.forSeller(sellerId));
    }

    @PostMapping("/sellers/{sellerId}/strikes")
    @Operation(
            summary = "Issue a strike directly (e.g. after an upheld report against the seller themselves)",
            description = "Upheld listing reports and misleading-verification revocations issue strikes "
                    + "automatically; use this for anything else. notes are shown to the seller."
    )
    public ResponseEntity<SellerStandingResponse> issueStrike(
            @PathVariable Long sellerId,
            @AuthenticationPrincipal KejafyOidcUser principal,
            @Valid @RequestBody IssueStrikeRequest request
    ) {
        standingService.strikeManually(sellerId, request.notes(), principal.getDomainUser());
        return ResponseEntity.ok(standingViews.forSeller(sellerId));
    }

    @PostMapping("/strikes/{strikeId}/lift")
    @Operation(summary = "Lift a strike (appeal upheld, or issued by mistake); standing is recalculated")
    public ResponseEntity<SellerStandingResponse> liftStrike(
            @PathVariable Long strikeId,
            @AuthenticationPrincipal KejafyOidcUser principal,
            @Valid @RequestBody LiftStrikeRequest request
    ) {
        var strike = standingService.lift(strikeId, request.reason(), principal.getDomainUser());
        return ResponseEntity.ok(standingViews.forSeller(strike.getSeller().getId()));
    }
}
