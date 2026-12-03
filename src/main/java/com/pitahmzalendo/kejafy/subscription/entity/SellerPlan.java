package com.pitahmzalendo.kejafy.subscription.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A seller plan an admin offers: what it costs, how long one purchase
 * lasts, and how many active listings it allows. Managed through
 * AdminSubscriptionController; there is no FREE row, since having no
 * current subscription IS the free tier (see SubscriptionSettings).
 *
 * code is the stable key stored on Subscription and PaymentTransaction
 * rows, so it can't change once created. Plans are never deleted, only
 * deactivated: a deactivated plan can't be bought, but sellers already on
 * it keep its terms until their time runs out.
 *
 * Editing price affects future purchases only (each PaymentTransaction
 * records what was charged). Editing listingLimit applies straight away
 * to everyone currently on the plan. A null listingLimit means unlimited.
 */
@Entity
@Table(name = "seller_plans")
public class SellerPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20, updatable = false)
    private String code;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "listing_limit")
    private Integer listingLimit;

    @Column(name = "duration_months", nullable = false)
    private int durationMonths = 1;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant updatedAt;

    protected SellerPlan() {
        // JPA
    }

    public SellerPlan(String code) {
        this.code = code;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    /** Null means unlimited. */
    public Integer getListingLimit() {
        return listingLimit;
    }

    public void setListingLimit(Integer listingLimit) {
        this.listingLimit = listingLimit;
    }

    public int getDurationMonths() {
        return durationMonths;
    }

    public void setDurationMonths(int durationMonths) {
        this.durationMonths = durationMonths;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
