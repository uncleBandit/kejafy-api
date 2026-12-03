package com.pitahmzalendo.kejafy.verification.controller;

import com.pitahmzalendo.kejafy.config.security.KejafyOidcUser;
import com.pitahmzalendo.kejafy.listing.dto.response.ListingDetailResponse;
import com.pitahmzalendo.kejafy.verification.dto.RevokeVerificationRequest;
import com.pitahmzalendo.kejafy.verification.dto.VerificationEventResponse;
import com.pitahmzalendo.kejafy.verification.dto.VerifyListingRequest;
import com.pitahmzalendo.kejafy.verification.service.VerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/verification/listings")
@Tag(name = "Admin: Verification", description = "Verify listings with recorded evidence; full audit trail")
@SecurityRequirement(name = "sessionCookie")
@PreAuthorize("hasRole('ADMIN')")
public class AdminVerificationController {

    private final VerificationService verificationService;

    public AdminVerificationController(VerificationService verificationService) {
        this.verificationService = verificationService;
    }

    @PostMapping("/{listingId}/verify")
    @Operation(
            summary = "Verify a published listing, recording the level and evidence",
            description = "Also used to change level (e.g. DOCUMENTS_CHECKED → INSPECTED after a visit). "
                    + "INSPECTED requires SITE_VISIT evidence. Upload documents first with "
                    + "POST /api/v1/uploads, purpose VERIFICATION_EVIDENCE."
    )
    public ResponseEntity<ListingDetailResponse> verify(
            @PathVariable Long listingId,
            @AuthenticationPrincipal KejafyOidcUser principal,
            @Valid @RequestBody VerifyListingRequest request
    ) {
        return ResponseEntity.ok(ListingDetailResponse.from(
                verificationService.verify(listingId, principal.getDomainUser(), request)));
    }

    @PostMapping("/{listingId}/revoke")
    @Operation(
            summary = "Remove a listing's verification, with a reason (it also stops being shown as featured)",
            description = "Set misleading=true if the listing misrepresented the property: the seller then "
                    + "gets a strike, and the reason is shown to them."
    )
    public ResponseEntity<ListingDetailResponse> revoke(
            @PathVariable Long listingId,
            @AuthenticationPrincipal KejafyOidcUser principal,
            @Valid @RequestBody RevokeVerificationRequest request
    ) {
        return ResponseEntity.ok(ListingDetailResponse.from(
                verificationService.revoke(listingId, principal.getDomainUser(), request.reason(), request.misleading())));
    }

    @GetMapping("/{listingId}/history")
    @Operation(summary = "Every verification decision on a listing, newest first: who, when, level, evidence")
    public ResponseEntity<List<VerificationEventResponse>> history(@PathVariable Long listingId) {
        return ResponseEntity.ok(verificationService.history(listingId).stream()
                .map(VerificationEventResponse::from).toList());
    }
}
