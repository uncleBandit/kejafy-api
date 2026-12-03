package com.pitahmzalendo.kejafy.verification.entity;

import com.pitahmzalendo.kejafy.listing.entity.Listing;
import com.pitahmzalendo.kejafy.listing.entity.VerificationLevel;
import com.pitahmzalendo.kejafy.user.entity.User;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * One entry in a listing's verification audit trail: who verified (or
 * revoked) it, when, at what level, and on what evidence. Append-only:
 * there are no setters and nothing updates or deletes these rows, so the
 * history can be trusted when a decision is questioned later.
 *
 * Listing.verified / verificationLevel hold the current state; this table
 * is how it got there. Only VerificationService writes it.
 *
 * reviewer is null only for entries written by the system itself.
 * documents are "private://verification-evidence/..." references
 * (UploadPurpose.VERIFICATION_EVIDENCE), opened through
 * GET /api/v1/admin/uploads/view.
 */
@Entity
@Table(
        name = "listing_verification_events",
        indexes = @Index(name = "idx_verification_event_listing", columnList = "listing_id, created_at")
)
public class ListingVerificationEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "listing_id", nullable = false, updatable = false)
    private Listing listing;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private VerificationAction action;

    // Level granted; null for REVOKED.
    @Enumerated(EnumType.STRING)
    @Column(length = 20, updatable = false)
    private VerificationLevel level;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "listing_verification_event_evidence",
            joinColumns = @JoinColumn(name = "event_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "evidence", nullable = false, length = 30)
    private Set<VerificationEvidence> evidence = EnumSet.noneOf(VerificationEvidence.class);

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "listing_verification_event_documents",
            joinColumns = @JoinColumn(name = "event_id"))
    @OrderColumn(name = "position")
    @Column(name = "document_ref", nullable = false, length = 500)
    private List<String> documents = new ArrayList<>();

    // Why: evidence details for VERIFIED, the reason for REVOKED.
    @Column(length = 2000, updatable = false)
    private String notes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id", updatable = false)
    private User reviewer;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected ListingVerificationEvent() {
        // JPA
    }

    private ListingVerificationEvent(Listing listing, VerificationAction action, VerificationLevel level,
                                     Set<VerificationEvidence> evidence, List<String> documents,
                                     String notes, User reviewer) {
        this.listing = listing;
        this.action = action;
        this.level = level;
        if (!evidence.isEmpty()) {
            this.evidence = EnumSet.copyOf(evidence);
        }
        this.documents = new ArrayList<>(documents);
        this.notes = notes;
        this.reviewer = reviewer;
    }

    public static ListingVerificationEvent verified(Listing listing, VerificationLevel level,
                                                    Set<VerificationEvidence> evidence, List<String> documents,
                                                    String notes, User reviewer) {
        return new ListingVerificationEvent(listing, VerificationAction.VERIFIED, level, evidence, documents,
                notes, reviewer);
    }

    public static ListingVerificationEvent revoked(Listing listing, String reason, User reviewer) {
        return new ListingVerificationEvent(listing, VerificationAction.REVOKED, null,
                Set.of(), List.of(), reason, reviewer);
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Listing getListing() {
        return listing;
    }

    public VerificationAction getAction() {
        return action;
    }

    public VerificationLevel getLevel() {
        return level;
    }

    public Set<VerificationEvidence> getEvidence() {
        return Set.copyOf(evidence);
    }

    public List<String> getDocuments() {
        return List.copyOf(documents);
    }

    public String getNotes() {
        return notes;
    }

    public User getReviewer() {
        return reviewer;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
