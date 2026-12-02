package com.pitahmzalendo.kejafy.upload.controller;

import com.pitahmzalendo.kejafy.config.security.KejafyOidcUser;
import com.pitahmzalendo.kejafy.upload.dto.CreateUploadRequest;
import com.pitahmzalendo.kejafy.upload.dto.UploadResponse;
import com.pitahmzalendo.kejafy.upload.service.StorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/uploads")
@Tag(name = "Uploads", description = "Presigned upload URLs for listing media and KYC documents")
public class UploadController {

    private final StorageService storageService;

    public UploadController(StorageService storageService) {
        this.storageService = storageService;
    }

    @PostMapping
    @Operation(
            summary = "Get a short-lived URL to upload one file to",
            description = "PUT the file to uploadUrl with the returned headers, then use fileUrl in the request " +
                    "that references it. LISTING_VIDEO and LISTING_PHOTO need the AGENT role; KYC_DOCUMENT " +
                    "(ID photos, selfies) is for agent applicants and stays private."
    )
    @ApiResponse(responseCode = "200", description = "Upload URL issued (valid for 15 minutes)")
    @ApiResponse(responseCode = "400", description = "File type, size or role not allowed")
    @ApiResponse(responseCode = "503", description = "Uploads aren't configured on this server")
    public ResponseEntity<UploadResponse> create(
            @AuthenticationPrincipal KejafyOidcUser principal,
            @Valid @RequestBody CreateUploadRequest request
    ) {
        return ResponseEntity.ok(storageService.createUpload(
                principal.getDomainUser(), request.purpose(), request.contentType(), request.sizeBytes()));
    }
}
