package com.pitahmzalendo.kejafy.listing.dto.response;

import com.pitahmzalendo.kejafy.listing.entity.Listing;
import com.pitahmzalendo.kejafy.listing.entity.ListingPurpose;
import com.pitahmzalendo.kejafy.listing.entity.ListingStatus;
import com.pitahmzalendo.kejafy.listing.entity.PropertyType;
import com.pitahmzalendo.kejafy.listing.entity.VerificationLevel;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;


/**
 * The full record, including the exact GPS pin — only ever built for:
 * the owning agent, an admin, or (via ListingFeedService) a signed-in user.
 * Never return this from an endpoint an unauthenticated or
 * non-subscribed customer can reach; use ListingFeedItemResponse there.
 *
 * verified/flaggedForReview/reportCount are the trust-layer fields (see
 * Listing + ReportService) — visible here since this DTO already only
 * goes to the agent themselves or an admin, never a public reader.
 */
public record ListingDetailResponse(
        Long id,
        Long agentId,
        String agentName,
        String agentPhone,
        String title,
        String description,
        PropertyType propertyType,
        ListingPurpose purpose,
        BigDecimal priceAmount,
        String priceCurrency,
        Integer bedrooms,
        Integer bathrooms,
        String neighbourhood,
        BigDecimal latitude,
        BigDecimal longitude,
        ListingStatus status,
        String rejectionReason,
        boolean verified,
        VerificationLevel verificationLevel,
        boolean flaggedForReview,
        long reportCount,
        long viewCount,
        long likeCount,
        long commentCount,
        List<ListingVideoResponse> videos,
        List<ListingAmenityResponse> amenities,
        EnvironmentProfileResponse environmentProfile,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime publishedAt,
        boolean featured,
        LocalDateTime featuredUntil
) {
    public static ListingDetailResponse from(Listing listing) {
        return new ListingDetailResponse(
                listing.getId(),
                listing.getAgent().getId(),
                listing.getAgent().getFirstName() + " " + listing.getAgent().getLastName(),
                listing.getAgent().getPhoneNumber(),
                listing.getTitle(),
                listing.getDescription(),
                listing.getPropertyType(),
                listing.getPurpose(),
                listing.getPriceAmount(),
                listing.getPriceCurrency(),
                listing.getBedrooms(),
                listing.getBathrooms(),
                listing.getNeighbourhood(),
                listing.getLatitude(),
                listing.getLongitude(),
                listing.getStatus(),
                listing.getRejectionReason(),
                listing.isVerified(),
                listing.getVerificationLevel(),
                listing.isFlaggedForReview(),
                listing.getReportCount(),
                listing.getViewCount(),
                listing.getLikeCount(),
                listing.getCommentCount(),
                listing.getVideos().stream().map(ListingVideoResponse::from).toList(),
                listing.getAmenities().stream().map(ListingAmenityResponse::from).toList(),
                EnvironmentProfileResponse.from(listing.getEnvironmentProfile()),
                listing.getCreatedAt(),
                listing.getUpdatedAt(),
                listing.getPublishedAt(),
                listing.isFeatured(),
                listing.getFeaturedUntil()
        );
    }
}