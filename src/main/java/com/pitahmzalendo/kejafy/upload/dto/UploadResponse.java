package com.pitahmzalendo.kejafy.upload.dto;

import java.time.Instant;
import java.util.Map;

/**
 * Where and how to send the file, and what to store afterwards.
 *
 * The client PUTs the raw bytes to uploadUrl with exactly these headers
 * (the URL's signature covers Content-Type and Content-Length), then sends
 * fileUrl wherever the file is referenced, e.g. AddListingVideoRequest.videoUrl
 * or AgentApplicationRequest.idDocumentFrontUrl.
 *
 * For KYC_DOCUMENT, fileUrl is a "private://" reference, not a web address:
 * only admins can open it, via GET /api/v1/admin/uploads/view.
 */
public record UploadResponse(
        String uploadUrl,
        String method,
        Map<String, String> headers,
        String fileUrl,
        Instant expiresAt
) {
}
