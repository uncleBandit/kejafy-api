package com.pitahmzalendo.kejafy.upload.dto;

import java.util.Set;

/**
 * What a file is for. Decides who may upload it, which bucket it lands in,
 * and what types and sizes are allowed.
 *
 * KYC_DOCUMENT (ID photos, selfies) and VERIFICATION_EVIDENCE (title
 * deeds, authority letters, inspection photos) go to the PRIVATE bucket and
 * are never publicly reachable; everything else is public.
 */
public enum UploadPurpose {
    LISTING_VIDEO(true, false, 200L * 1024 * 1024, Set.of("video/mp4", "video/quicktime", "video/webm")),
    LISTING_PHOTO(true, false, 10L * 1024 * 1024, Set.of("image/jpeg", "image/png", "image/webp")),
    KYC_DOCUMENT(false, true, 10L * 1024 * 1024, Set.of("image/jpeg", "image/png", "image/webp")),
    /** Evidence behind a listing verification; private. Agents or admins (see VerificationService). */
    VERIFICATION_EVIDENCE(true, true, 15L * 1024 * 1024,
            Set.of("image/jpeg", "image/png", "image/webp", "application/pdf")),
    /** A user's profile photo; public, any signed-in user. */
    AVATAR(false, false, 5L * 1024 * 1024, Set.of("image/jpeg", "image/png", "image/webp"));

    private final boolean agentOnly;
    private final boolean privateFile;
    private final long maxBytes;
    private final Set<String> contentTypes;

    UploadPurpose(boolean agentOnly, boolean privateFile, long maxBytes, Set<String> contentTypes) {
        this.agentOnly = agentOnly;
        this.privateFile = privateFile;
        this.maxBytes = maxBytes;
        this.contentTypes = contentTypes;
    }

    public boolean agentOnly() { return agentOnly; }
    public boolean privateFile() { return privateFile; }
    public long maxBytes() { return maxBytes; }
    public Set<String> contentTypes() { return contentTypes; }
}
