package com.pitahmzalendo.kejafy.subscription.entity;


import com.pitahmzalendo.kejafy.user.entity.User;
import jakarta.persistence.*;

import java.time.Instant;

/**
 * A seller's paid plan for a period: "which plan does this seller have,
 * and until when". Payment attempts live in PaymentTransaction; one
 * Subscription row can be extended (and moved to another plan) by many of
 * them. Read it through SubscriptionService, which owns the rule for what
 * counts as current, rather than checking these fields directly.
 *
 * plan holds a SellerPlan code. Rows with a retired seeker plan
 * (MONTHLY/YEARLY) are history from before seekers became free; they have
 * no SellerPlan row, so SubscriptionService ignores them.
 */
@Entity
@Table(name = "subscriptions")
public class Subscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "plan", nullable = false, length = 20)
    private String planCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionStatus status;

    @Column(nullable = false)
    private Instant startsAt;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Subscription() {
        // JPA
    }

    public Subscription(User user, String planCode, Instant startsAt, Instant expiresAt) {
        this.user = user;
        this.planCode = planCode;
        this.status = SubscriptionStatus.ACTIVE;
        this.startsAt = startsAt;
        this.expiresAt = expiresAt;
    }

    /** True if this subscription is currently active and not past its expiry. */
    public boolean isCurrentlyActive() {
        return status == SubscriptionStatus.ACTIVE && Instant.now().isBefore(expiresAt);
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public String getPlanCode() {
        return planCode;
    }

    public void setPlanCode(String planCode) {
        this.planCode = planCode;
    }

    public SubscriptionStatus getStatus() {
        return status;
    }

    public void setStatus(SubscriptionStatus status) {
        this.status = status;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
