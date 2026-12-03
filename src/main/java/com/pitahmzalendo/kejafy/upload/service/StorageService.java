package com.pitahmzalendo.kejafy.upload.service;

import com.pitahmzalendo.kejafy.upload.dto.UploadPurpose;
import com.pitahmzalendo.kejafy.upload.dto.UploadResponse;
import com.pitahmzalendo.kejafy.upload.exception.StorageNotConfiguredException;
import com.pitahmzalendo.kejafy.upload.exception.UploadException;
import com.pitahmzalendo.kejafy.user.entity.User;
import com.pitahmzalendo.kejafy.user.entity.UserRole;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

/**
 * Hands out short-lived presigned URLs so the app uploads files straight to
 * Cloudflare R2 (any S3-compatible store works) instead of streaming them
 * through this server.
 *
 * Two buckets: a public one for listing media, served from
 * app.storage.public-base-url, and a private one for KYC documents, which
 * are only ever read through short-lived presigned GETs for admins.
 *
 * Uploads stay switched off (StorageNotConfiguredException → 503) until the
 * STORAGE_* settings exist, so the app still boots without them.
 */
@Service
public class StorageService {

    /** Prefix for references to files in the private bucket. */
    public static final String PRIVATE_SCHEME = "private://";

    private static final Duration UPLOAD_TTL = Duration.ofMinutes(15);
    private static final Duration VIEW_TTL = Duration.ofMinutes(5);

    private final String publicBucket;
    private final String publicBaseUrl;
    private final String privateBucket;
    private final S3Presigner presigner; // null when not configured

    public StorageService(
            @Value("${app.storage.endpoint:}") String endpoint,
            @Value("${app.storage.region:auto}") String region,
            @Value("${app.storage.access-key:}") String accessKey,
            @Value("${app.storage.secret-key:}") String secretKey,
            @Value("${app.storage.public-bucket:}") String publicBucket,
            @Value("${app.storage.public-base-url:}") String publicBaseUrl,
            @Value("${app.storage.private-bucket:}") String privateBucket
    ) {
        this.publicBucket = publicBucket;
        this.publicBaseUrl = publicBaseUrl.replaceAll("/+$", "");
        this.privateBucket = privateBucket;

        boolean configured = !endpoint.isBlank() && !accessKey.isBlank() && !secretKey.isBlank()
                && !publicBucket.isBlank() && !this.publicBaseUrl.isBlank() && !privateBucket.isBlank();
        this.presigner = configured
                ? S3Presigner.builder()
                    .endpointOverride(URI.create(endpoint))
                    .region(Region.of(region))
                    .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
                    // Path-style works on R2 and MinIO alike.
                    .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                    .build()
                : null;
    }

    public UploadResponse createUpload(User user, UploadPurpose purpose, String contentType, long sizeBytes) {
        if (presigner == null) {
            throw new StorageNotConfiguredException();
        }
        if (purpose.agentOnly() && user.getRole() != UserRole.AGENT && user.getRole() != UserRole.ADMIN) {
            throw new UploadException("Only agents can upload listing media.");
        }
        String type = contentType.toLowerCase().trim();
        if (!purpose.contentTypes().contains(type)) {
            throw new UploadException("Unsupported file type " + contentType + ". Allowed: " + purpose.contentTypes());
        }
        if (sizeBytes > purpose.maxBytes()) {
            throw new UploadException("File is too large. The limit is " + (purpose.maxBytes() / (1024 * 1024)) + " MB.");
        }

        String key = purpose.name().toLowerCase().replace('_', '-') + "/" + user.getId() + "/"
                + UUID.randomUUID() + extensionFor(type);
        String bucket = purpose.privateFile() ? privateBucket : publicBucket;

        var presigned = presigner.presignPutObject(PutObjectPresignRequest.builder()
                .signatureDuration(UPLOAD_TTL)
                .putObjectRequest(PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(key)
                        .contentType(type)
                        .contentLength(sizeBytes)
                        .build())
                .build());

        String fileUrl = purpose.privateFile() ? PRIVATE_SCHEME + key : publicBaseUrl + "/" + key;
        return new UploadResponse(
                presigned.url().toString(),
                "PUT",
                Map.of("Content-Type", type, "Content-Length", String.valueOf(sizeBytes)),
                fileUrl,
                presigned.expiration()
        );
    }

    /** A short-lived link to look at a private file, e.g. an applicant's ID photo. */
    public URI privateViewUrl(String reference) {
        if (presigner == null) {
            throw new StorageNotConfiguredException();
        }
        if (reference == null || !reference.startsWith(PRIVATE_SCHEME)) {
            throw new UploadException("Not a private file reference.");
        }
        String key = reference.substring(PRIVATE_SCHEME.length());
        if (key.isBlank() || key.contains("..")) {
            throw new UploadException("Not a private file reference.");
        }
        var presigned = presigner.presignGetObject(GetObjectPresignRequest.builder()
                .signatureDuration(VIEW_TTL)
                .getObjectRequest(GetObjectRequest.builder().bucket(privateBucket).key(key).build())
                .build());
        return URI.create(presigned.url().toString());
    }

    public boolean isConfigured() {
        return presigner != null;
    }

    @PreDestroy
    void close() {
        if (presigner != null) presigner.close();
    }

    private static String extensionFor(String contentType) {
        return switch (contentType) {
            case "video/mp4" -> ".mp4";
            case "video/quicktime" -> ".mov";
            case "video/webm" -> ".webm";
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            case "application/pdf" -> ".pdf";
            default -> "";
        };
    }
}
