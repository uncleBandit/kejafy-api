package com.pitahmzalendo.kejafy.standing.entity;

import com.pitahmzalendo.kejafy.user.entity.User;
import jakarta.persistence.*;

import java.time.Instant;

/**
 * One strike against a seller. Counts toward their standing while it is
 * active: not expired (12 months after issue) and not lifted. Lifting
 * (on appeal, or a mistake) is the only change ever made to a row, and it
 * records who lifted it and why; strikes are never deleted, so the
 * seller's full record stays visible to admins.
 *
 * notes are shown to the seller: write them as an explanation to them.
 */
@Entity
@Table(
        name = "seller_strikes",
        indexes = {
                @Index(name = "idx_strike_seller", columnList = "seller_id, expires_at"),
                @Index(name = "idx_strike_listing", columnList = "listing_id")
        }
)
public class SellerStrike {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false, updatable = false)
    private User seller;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40, updatable = false)
    private StrikeReason reason;

    @Column(name = "listing_id", updatable = false)
    private Long listingId;

    @Column(name = "report_id", updatable = false)
    private Long reportId;

    @Column(length = 2000, updatable = false)
    private String notes;

    // Null when issued automatically with no admin in the loop.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "issued_by_id", updatable = false)
    private User issuedBy;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false, updatable = false)
    private Instant expiresAt;

    private Instant liftedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lifted_by_id")
    private User liftedBy;

    @Column(length = 2000)
    private String liftReason;

    protected SellerStrike() {
        // JPA
    }

    public SellerStrike(User seller, StrikeReason reason, Long listingId, Long reportId, String notes,
                        User issuedBy, Instant createdAt, Instant expiresAt) {
        this.seller = seller;
        this.reason = reason;
        this.listingId = listingId;
        this.reportId = reportId;
        this.notes = notes;
        this.issuedBy = issuedBy;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public boolean isActive(Instant now) {
        return liftedAt == null && now.isBefore(expiresAt);
    }

    public void lift(User admin, String reason) {
        if (liftedAt != null) {
            return;
        }
        this.liftedAt = Instant.now();
        this.liftedBy = admin;
        this.liftReason = reason;
    }

    public Long getId() {
        return id;
    }

    public User getSeller() {
        return seller;
    }

    public StrikeReason getReason() {
        return reason;
    }

    public Long getListingId() {
        return listingId;
    }

    public Long getReportId() {
        return reportId;
    }

    public String getNotes() {
        return notes;
    }

    public User getIssuedBy() {
        return issuedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getLiftedAt() {
        return liftedAt;
    }

    public User getLiftedBy() {
        return liftedBy;
    }

    public String getLiftReason() {
        return liftReason;
    }
}
