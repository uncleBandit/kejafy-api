package com.pitahmzalendo.kejafy.upload;

import com.pitahmzalendo.kejafy.upload.dto.UploadPurpose;
import com.pitahmzalendo.kejafy.upload.exception.UploadException;
import com.pitahmzalendo.kejafy.upload.service.StorageService;
import com.pitahmzalendo.kejafy.user.entity.User;
import com.pitahmzalendo.kejafy.user.entity.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.lang.reflect.Field;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * End-to-end check of presigned uploads against a real S3-compatible store.
 * Skipped unless S3_TEST_ENDPOINT is set, e.g. a local MinIO:
 *
 *   S3_TEST_ENDPOINT=http://127.0.0.1:59000 S3_TEST_ACCESS_KEY=… S3_TEST_SECRET_KEY=… \
 *   S3_TEST_PUBLIC_BUCKET=media S3_TEST_PRIVATE_BUCKET=private ./mvnw test -Dtest=StorageServiceS3IT
 *
 * The public bucket must allow anonymous reads; the private one must not.
 */
@EnabledIfEnvironmentVariable(named = "S3_TEST_ENDPOINT", matches = ".+")
class StorageServiceS3IT {

    private final String endpoint = System.getenv("S3_TEST_ENDPOINT");
    private final String publicBucket = System.getenv("S3_TEST_PUBLIC_BUCKET");
    private final StorageService storage = new StorageService(
            endpoint, "auto", System.getenv("S3_TEST_ACCESS_KEY"), System.getenv("S3_TEST_SECRET_KEY"),
            publicBucket, endpoint + "/" + publicBucket, System.getenv("S3_TEST_PRIVATE_BUCKET"));
    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void agentUploadsListingVideoThatAnyoneCanThenDownload() throws Exception {
        byte[] video = "fake mp4 bytes".getBytes(StandardCharsets.UTF_8);
        var upload = storage.createUpload(user(7L, UserRole.AGENT), UploadPurpose.LISTING_VIDEO, "video/mp4", video.length);

        assertThat(put(upload.uploadUrl(), "video/mp4", video)).isEqualTo(200);
        var download = http.send(HttpRequest.newBuilder(URI.create(upload.fileUrl())).build(), HttpResponse.BodyHandlers.ofByteArray());
        assertThat(download.statusCode()).isEqualTo(200);
        assertThat(download.body()).isEqualTo(video);
        assertThat(upload.fileUrl()).contains("/listing-video/7/").endsWith(".mp4");
    }

    @Test
    void kycDocumentIsPrivateButAdminsCanViewItThroughASignedLink() throws Exception {
        byte[] photo = "fake jpeg".getBytes(StandardCharsets.UTF_8);
        var upload = storage.createUpload(user(8L, UserRole.CUSTOMER), UploadPurpose.KYC_DOCUMENT, "image/jpeg", photo.length);
        assertThat(upload.fileUrl()).startsWith(StorageService.PRIVATE_SCHEME);
        assertThat(put(upload.uploadUrl(), "image/jpeg", photo)).isEqualTo(200);

        String key = upload.fileUrl().substring(StorageService.PRIVATE_SCHEME.length());
        var anonymous = http.send(HttpRequest.newBuilder(URI.create(endpoint + "/" + System.getenv("S3_TEST_PRIVATE_BUCKET") + "/" + key)).build(),
                HttpResponse.BodyHandlers.discarding());
        assertThat(anonymous.statusCode()).isEqualTo(403);

        var signed = http.send(HttpRequest.newBuilder(storage.privateViewUrl(upload.fileUrl())).build(), HttpResponse.BodyHandlers.ofByteArray());
        assertThat(signed.statusCode()).isEqualTo(200);
        assertThat(signed.body()).isEqualTo(photo);
    }

    @Test
    void uploadingMoreBytesThanDeclaredIsRejectedByTheStore() throws Exception {
        var upload = storage.createUpload(user(7L, UserRole.AGENT), UploadPurpose.LISTING_PHOTO, "image/jpeg", 4);
        assertThat(put(upload.uploadUrl(), "image/jpeg", "much more than four bytes".getBytes(StandardCharsets.UTF_8)))
                .isNotEqualTo(200);
    }

    @Test
    void customersCannotUploadListingMediaAndLimitsAreEnforced() {
        assertThatThrownBy(() -> storage.createUpload(user(9L, UserRole.CUSTOMER), UploadPurpose.LISTING_VIDEO, "video/mp4", 10))
                .isInstanceOf(UploadException.class);
        assertThatThrownBy(() -> storage.createUpload(user(7L, UserRole.AGENT), UploadPurpose.LISTING_VIDEO, "application/pdf", 10))
                .isInstanceOf(UploadException.class);
        assertThatThrownBy(() -> storage.createUpload(user(7L, UserRole.AGENT), UploadPurpose.LISTING_PHOTO, "image/jpeg", 50L * 1024 * 1024))
                .isInstanceOf(UploadException.class);
        assertThatThrownBy(() -> storage.privateViewUrl("private://../other-bucket/x"))
                .isInstanceOf(UploadException.class);
    }

    private int put(String url, String contentType, byte[] body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(url))
                        .header("Content-Type", contentType)
                        .PUT(HttpRequest.BodyPublishers.ofByteArray(body))
                        .build(),
                HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private static User user(Long id, UserRole role) throws Exception {
        User user = new User();
        user.setRole(role);
        Field field = User.class.getDeclaredField("id");
        field.setAccessible(true);
        field.set(user, id);
        return user;
    }
}
