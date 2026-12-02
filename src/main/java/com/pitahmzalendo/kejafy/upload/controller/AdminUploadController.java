package com.pitahmzalendo.kejafy.upload.controller;

import com.pitahmzalendo.kejafy.upload.service.StorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/uploads")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin: uploads", description = "Viewing private files such as KYC documents")
public class AdminUploadController {

    private final StorageService storageService;

    public AdminUploadController(StorageService storageService) {
        this.storageService = storageService;
    }

    @GetMapping("/view")
    @Operation(summary = "Open a private file (e.g. an applicant's ID photo) via a 5-minute link")
    public ResponseEntity<Void> view(@RequestParam("ref") String reference) {
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(storageService.privateViewUrl(reference))
                .build();
    }
}
