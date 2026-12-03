package com.pitahmzalendo.kejafy.subscription.service;

import com.pitahmzalendo.kejafy.listing.entity.ListingStatus;
import com.pitahmzalendo.kejafy.listing.repository.ListingRepository;
import com.pitahmzalendo.kejafy.subscription.config.SubscriptionProperties;
import com.pitahmzalendo.kejafy.subscription.entity.SellerPlan;
import com.pitahmzalendo.kejafy.subscription.entity.Subscription;
import com.pitahmzalendo.kejafy.subscription.entity.SubscriptionSettings;
import com.pitahmzalendo.kejafy.subscription.entity.SubscriptionStatus;
import com.pitahmzalendo.kejafy.subscription.repository.SellerPlanRepository;
import com.pitahmzalendo.kejafy.subscription.repository.SubscriptionRepository;
import com.pitahmzalendo.kejafy.subscription.repository.SubscriptionSettingsRepository;
import com.pitahmzalendo.kejafy.user.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.Period;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.EnumSet;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Single source of truth for seller entitlements: whether the launch
 * free period is on, which plan a seller is on, and how many active
 * listings that allows. Seekers (CUSTOMERs) are free and never pass
 * through here.
 *
 * The rule, in order:
 *   1. While the free period runs (SubscriptionSettings.freePeriodEndsAt
 *      in the future) every seller gets the free-period cap, whatever
 *      plan they hold (plans can't be bought then anyway).
 *   2. Otherwise a seller with a current plan gets that plan's limit
 *      (which may itself be unlimited).
 *   3. Otherwise they get the free-tier limit from SubscriptionSettings.
 *
 * "Active listings" means PUBLISHED or PENDING_REVIEW, so a seller can't
 * fill the moderation queue past their limit either. When the free period
 * ends or a paid plan lapses, nothing is taken down: listings already live
 * stay live, and the seller simply can't submit more until they're back
 * under their limit or buy a plan. ListingService#submitForReview is the
 * one place that enforces it.
 */
@Service
@Transactional(readOnly = true)
public class SubscriptionService {

    public static final Set<ListingStatus> ACTIVE_LISTING_STATUSES =
            EnumSet.of(ListingStatus.PUBLISHED, ListingStatus.PENDING_REVIEW);

    /** A seller's current subscription together with the plan it's on. */
    public record ActivePlan(Subscription subscription, SellerPlan plan) {
    }

    private final SubscriptionRepository subscriptionRepository;
    private final SellerPlanRepository sellerPlanRepository;
    private final SubscriptionSettingsRepository settingsRepository;
    private final ListingRepository listingRepository;
    private final SubscriptionProperties properties;

    public SubscriptionService(SubscriptionRepository subscriptionRepository,
                               SellerPlanRepository sellerPlanRepository,
                               SubscriptionSettingsRepository settingsRepository,
                               ListingRepository listingRepository,
                               SubscriptionProperties properties) {
        this.subscriptionRepository = subscriptionRepository;
        this.sellerPlanRepository = sellerPlanRepository;
        this.settingsRepository = settingsRepository;
        this.listingRepository = listingRepository;
        this.properties = properties;
    }

    /**
     * The platform-wide settings row. SubscriptionBootstrap creates it on
     * startup; if it's somehow missing, fall back to enforcing the free
     * tier rather than silently giving everyone unlimited listings.
     */
    public SubscriptionSettings settings() {
        return settingsRepository.findById(SubscriptionSettings.SINGLETON_ID)
                .orElseGet(() -> new SubscriptionSettings(null, null, properties.getFreeListingLimit()));
    }

    public boolean isFreePeriodActive() {
        return settings().isFreePeriodActive(Instant.now());
    }

    /**
     * The seller plan currently in force for this user, if any. Rows whose
     * code has no SellerPlan (the retired seeker MONTHLY/YEARLY) never count.
     */
    public Optional<ActivePlan> currentPlan(User user) {
        if (user == null) {
            return Optional.empty();
        }
        for (Subscription s : subscriptionRepository.findByUserAndStatusOrderByExpiresAtDesc(
                user, SubscriptionStatus.ACTIVE)) {
            if (!s.isCurrentlyActive()) {
                continue;
            }
            Optional<SellerPlan> plan = sellerPlanRepository.findByCode(s.getPlanCode());
            if (plan.isPresent()) {
                return Optional.of(new ActivePlan(s, plan.get()));
            }
        }
        return Optional.empty();
    }

    /**
     * How many listings this seller may have PUBLISHED or PENDING_REVIEW
     * at once. Empty means no limit (an unlimited plan, or an uncapped
     * free period).
     */
    public OptionalInt listingLimitFor(User seller) {
        SubscriptionSettings settings = settings();
        if (settings.isFreePeriodActive(Instant.now())) {
            Integer cap = settings.getFreePeriodListingLimit();
            return cap == null ? OptionalInt.empty() : OptionalInt.of(cap);
        }
        Optional<ActivePlan> current = currentPlan(seller);
        if (current.isPresent()) {
            Integer limit = current.get().plan().getListingLimit();
            return limit == null ? OptionalInt.empty() : OptionalInt.of(limit);
        }
        return OptionalInt.of(settings.getFreeListingLimit());
    }

    /** How many of this seller's listings count toward their limit right now. */
    public long activeListingCount(User seller) {
        return listingRepository.countByAgentAndStatusIn(seller, ACTIVE_LISTING_STATUSES);
    }

    /**
     * Called by PaymentService once a payment succeeds (M-Pesa callback
     * confirmed via re-query, or a verified Stripe webhook). Never called
     * from a controller: a confirmed payment is the only valid trigger.
     *
     * months is the plan length recorded on the payment when it started,
     * so an admin editing the plan mid-checkout doesn't change what the
     * seller paid for. The plan only has to still exist: a seller who paid
     * for a plan that was deactivated mid-checkout still gets it.
     *
     * With no current seller plan (first purchase, or a lapsed one), a new
     * one starts now. With a current plan, the time is added on top of its
     * existing expiry so renewing early loses nothing, and the plan
     * switches to the one just paid for. An upgrade applies straight away
     * to the time already left; there is no proration.
     */
    @Transactional
    public Subscription activateOrExtend(User user, String planCode, int months) {
        if (!sellerPlanRepository.existsByCode(planCode)) {
            throw new IllegalArgumentException("No seller plan " + planCode + "; it cannot be activated.");
        }
        if (months < 1) {
            throw new IllegalArgumentException("A plan must run for at least one month.");
        }

        Optional<ActivePlan> existing = currentPlan(user);
        if (existing.isPresent()) {
            Subscription current = existing.get().subscription();
            current.setPlanCode(planCode);
            current.setExpiresAt(monthsAfter(current.getExpiresAt(), months));
            return current;
        }

        Instant now = Instant.now();
        return subscriptionRepository.save(new Subscription(user, planCode, now, monthsAfter(now, months)));
    }

    private Instant monthsAfter(Instant from, int months) {
        return ZonedDateTime.ofInstant(from, ZoneOffset.UTC).plus(Period.ofMonths(months)).toInstant();
    }
}
