package com.pitahmzalendo.kejafy.subscription.entity;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * Platform-wide billing switches, as a single row (id = 1) that admins
 * edit through AdminSubscriptionController.
 *
 * freePeriodEndsAt: until this moment plans can't be bought and every
 * seller gets freePeriodListingLimit active listings instead of their
 * plan or free-tier limit. Null, or a time in the
 * past, means subscriptions are enforced. SubscriptionBootstrap sets it
 * to first start + app.subscription.free-period-months (6 by default).
 *
 * freePeriodListingLimit: the per-seller cap during the free period. It
 * exists so free doesn't mean flooding the feed: trust before scale.
 * Null means unlimited (an explicit admin choice).
 *
 * freeListingLimit: how many active listings a seller with no current
 * plan may have once the free period is over.
 */
@Entity
@Table(name = "subscription_settings")
public class SubscriptionSettings {

    public static final long SINGLETON_ID = 1L;

    @Id
    private Long id = SINGLETON_ID;

    @Column(name = "free_period_ends_at")
    private Instant freePeriodEndsAt;

    @Column(name = "free_period_listing_limit")
    private Integer freePeriodListingLimit;

    @Column(name = "free_listing_limit", nullable = false)
    private int freeListingLimit;

    private Instant updatedAt;

    protected SubscriptionSettings() {
        // JPA
    }

    public SubscriptionSettings(Instant freePeriodEndsAt, Integer freePeriodListingLimit, int freeListingLimit) {
        this.freePeriodEndsAt = freePeriodEndsAt;
        this.freePeriodListingLimit = freePeriodListingLimit;
        this.freeListingLimit = freeListingLimit;
    }

    @PrePersist
    @PreUpdate
    protected void touch() {
        updatedAt = Instant.now();
    }

    public boolean isFreePeriodActive(Instant now) {
        return freePeriodEndsAt != null && now.isBefore(freePeriodEndsAt);
    }

    public Long getId() {
        return id;
    }

    public Instant getFreePeriodEndsAt() {
        return freePeriodEndsAt;
    }

    public void setFreePeriodEndsAt(Instant freePeriodEndsAt) {
        this.freePeriodEndsAt = freePeriodEndsAt;
    }

    /** Null means unlimited. */
    public Integer getFreePeriodListingLimit() {
        return freePeriodListingLimit;
    }

    public void setFreePeriodListingLimit(Integer freePeriodListingLimit) {
        this.freePeriodListingLimit = freePeriodListingLimit;
    }

    public int getFreeListingLimit() {
        return freeListingLimit;
    }

    public void setFreeListingLimit(int freeListingLimit) {
        this.freeListingLimit = freeListingLimit;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
