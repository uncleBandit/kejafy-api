package com.pitahmzalendo.kejafy.preference.entity;

import com.pitahmzalendo.kejafy.listing.entity.PropertyType;
import com.pitahmzalendo.kejafy.user.entity.User;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;

/**
 * What a home seeker is looking for: set during onboarding, edited from
 * the profile, and used by the app as its default search. One row per user;
 * every field is optional ("no preference").
 */
@Entity
@Table(name = "home_preferences")
public class HomePreferences {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true, updatable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private HomeIntent intent;

    /** Free text, matched like the search's neighbourhood filter. */
    @Column(length = 120)
    private String neighbourhood;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "home_preference_property_types", joinColumns = @JoinColumn(name = "preferences_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "property_type", length = 30, nullable = false)
    private Set<PropertyType> propertyTypes = EnumSet.noneOf(PropertyType.class);

    @Column(precision = 14, scale = 2)
    private BigDecimal minPrice;

    @Column(precision = 14, scale = 2)
    private BigDecimal maxPrice;

    private Integer minBedrooms;

    @Column(nullable = false)
    private boolean notificationsEnabled;

    @Column(nullable = false)
    private Instant updatedAt;

    protected HomePreferences() {
        // JPA
    }

    public HomePreferences(User user) {
        this.user = user;
    }

    /** Replaces every field: PUT semantics, so a cleared field becomes "no preference". */
    public void replace(HomeIntent intent, String neighbourhood, Set<PropertyType> propertyTypes,
                        BigDecimal minPrice, BigDecimal maxPrice, Integer minBedrooms,
                        boolean notificationsEnabled, Instant now) {
        this.intent = intent;
        this.neighbourhood = neighbourhood;
        this.propertyTypes.clear();
        if (propertyTypes != null) {
            this.propertyTypes.addAll(propertyTypes);
        }
        this.minPrice = minPrice;
        this.maxPrice = maxPrice;
        this.minBedrooms = minBedrooms;
        this.notificationsEnabled = notificationsEnabled;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public HomeIntent getIntent() { return intent; }
    public String getNeighbourhood() { return neighbourhood; }
    public Set<PropertyType> getPropertyTypes() { return propertyTypes; }
    public BigDecimal getMinPrice() { return minPrice; }
    public BigDecimal getMaxPrice() { return maxPrice; }
    public Integer getMinBedrooms() { return minBedrooms; }
    public boolean isNotificationsEnabled() { return notificationsEnabled; }
    public Instant getUpdatedAt() { return updatedAt; }
}
