package com.pitahmzalendo.kejafy.subscription.service;

import com.pitahmzalendo.kejafy.subscription.dto.SellerPlanRequest;
import com.pitahmzalendo.kejafy.subscription.dto.SubscriptionSettingsRequest;
import com.pitahmzalendo.kejafy.subscription.entity.SellerPlan;
import com.pitahmzalendo.kejafy.subscription.entity.SubscriptionSettings;
import com.pitahmzalendo.kejafy.subscription.exception.PlanNotFoundException;
import com.pitahmzalendo.kejafy.subscription.exception.SubscriptionException;
import com.pitahmzalendo.kejafy.subscription.repository.SellerPlanRepository;
import com.pitahmzalendo.kejafy.subscription.repository.SubscriptionSettingsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * The admin-managed catalogue: which plans exist, what they cost, and the
 * platform-wide free period / free tier. Reads used by sellers and the
 * payment flow live here too, so there is one place that decides what
 * "can be bought" means.
 */
@Service
@Transactional(readOnly = true)
public class SellerPlanService {

    private static final Logger log = LoggerFactory.getLogger(SellerPlanService.class);

    // Codes of the retired seeker plans. Old subscription/payment rows
    // still carry them, so a new plan with one of these codes would
    // suddenly turn those rows into live seller entitlements.
    private static final Set<String> RESERVED_CODES = Set.of("MONTHLY", "YEARLY", "FREE");

    private final SellerPlanRepository planRepository;
    private final SubscriptionSettingsRepository settingsRepository;

    public SellerPlanService(SellerPlanRepository planRepository,
                             SubscriptionSettingsRepository settingsRepository) {
        this.planRepository = planRepository;
        this.settingsRepository = settingsRepository;
    }

    public List<SellerPlan> activePlans() {
        return planRepository.findByActiveTrueOrderByDisplayOrderAscIdAsc();
    }

    public List<SellerPlan> allPlans() {
        return planRepository.findAllByOrderByDisplayOrderAscIdAsc();
    }

    public SellerPlan getPlan(String code) {
        return planRepository.findByCode(normalize(code)).orElseThrow(() -> new PlanNotFoundException(code));
    }

    /** True if a plan with this code exists, active or not. Retired seeker codes never do. */
    public boolean planExists(String code) {
        return code != null && planRepository.existsByCode(normalize(code));
    }

    /** The plan with this code, if it exists and is currently offered. */
    public Optional<SellerPlan> findPurchasable(String code) {
        if (code == null) {
            return Optional.empty();
        }
        return planRepository.findByCode(normalize(code)).filter(SellerPlan::isActive);
    }

    @Transactional
    public SellerPlan createPlan(SellerPlanRequest request) {
        if (request.code() == null || request.code().isBlank()) {
            throw new SubscriptionException("code is required when creating a plan.");
        }
        String code = normalize(request.code());
        if (RESERVED_CODES.contains(code)) {
            throw new SubscriptionException(code + " is reserved; choose another code.");
        }
        if (planRepository.existsByCode(code)) {
            throw new SubscriptionException("A plan with code " + code + " already exists.");
        }
        SellerPlan plan = new SellerPlan(code);
        apply(plan, request);
        plan = planRepository.save(plan);
        log.info("Seller plan created: code={} price={} limit={} months={}",
                code, plan.getPrice(), plan.getListingLimit(), plan.getDurationMonths());
        return plan;
    }

    @Transactional
    public SellerPlan updatePlan(String code, SellerPlanRequest request) {
        SellerPlan plan = getPlan(code);
        apply(plan, request);
        log.info("Seller plan updated: code={} price={} limit={} months={} active={}",
                plan.getCode(), plan.getPrice(), plan.getListingLimit(), plan.getDurationMonths(), plan.isActive());
        return plan;
    }

    @Transactional
    public SubscriptionSettings updateSettings(SubscriptionSettingsRequest request) {
        boolean unlimited = Boolean.TRUE.equals(request.freePeriodUnlimited());
        if (!unlimited && request.freePeriodListingLimit() == null) {
            throw new SubscriptionException(
                    "Set freePeriodListingLimit, or freePeriodUnlimited=true for no cap during the free period.");
        }
        SubscriptionSettings settings = settingsRepository.findById(SubscriptionSettings.SINGLETON_ID)
                .orElseGet(() -> new SubscriptionSettings(null, null, request.freeListingLimit()));
        settings.setFreePeriodEndsAt(request.freePeriodEndsAt());
        settings.setFreePeriodListingLimit(unlimited ? null : request.freePeriodListingLimit());
        settings.setFreeListingLimit(request.freeListingLimit());
        settings = settingsRepository.save(settings);
        log.info("Subscription settings updated: freePeriodEndsAt={} freePeriodListingLimit={} freeListingLimit={}",
                settings.getFreePeriodEndsAt(), settings.getFreePeriodListingLimit(), settings.getFreeListingLimit());
        return settings;
    }

    private void apply(SellerPlan plan, SellerPlanRequest request) {
        boolean unlimited = Boolean.TRUE.equals(request.unlimitedListings());
        if (!unlimited && request.listingLimit() == null) {
            throw new SubscriptionException("Set listingLimit, or unlimitedListings=true for a plan with no cap.");
        }
        plan.setName(request.name().trim());
        plan.setDescription(request.description() == null || request.description().isBlank()
                ? null : request.description().trim());
        plan.setPrice(request.price());
        plan.setListingLimit(unlimited ? null : request.listingLimit());
        plan.setDurationMonths(request.durationMonths());
        if (request.displayOrder() != null) {
            plan.setDisplayOrder(request.displayOrder());
        }
        if (request.active() != null) {
            plan.setActive(request.active());
        }
    }

    private static String normalize(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }
}
