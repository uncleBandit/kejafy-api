package com.pitahmzalendo.kejafy.subscription.config;

import com.pitahmzalendo.kejafy.config.schema.PlanConstraintMigration;
import com.pitahmzalendo.kejafy.subscription.entity.SellerPlan;
import com.pitahmzalendo.kejafy.subscription.entity.SubscriptionSettings;
import com.pitahmzalendo.kejafy.subscription.repository.SellerPlanRepository;
import com.pitahmzalendo.kejafy.subscription.repository.SubscriptionSettingsRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.Period;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

/**
 * Writes the starting billing data the first time the app runs against
 * a database that doesn't have it yet, then never touches it again
 * (admins own it from then on):
 *
 *  - the settings row, with the launch free period ending
 *    app.subscription.free-period-months after this first start and a
 *    per-seller cap of app.subscription.free-period-listing-limit during it;
 *  - the STARTER / PROFESSIONAL / AGENCY plans, priced from the
 *    PLAN_* environment variables, so an existing deployment keeps the
 *    prices it was already charging.
 *
 * Runs in @PostConstruct, after Hibernate's schema update and the plan
 * constraint migration, and before the web server takes traffic.
 */
@Component
public class SubscriptionBootstrap {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionBootstrap.class);

    private final SellerPlanRepository planRepository;
    private final SubscriptionSettingsRepository settingsRepository;
    private final SubscriptionProperties properties;
    private final TransactionTemplate tx;

    public SubscriptionBootstrap(SellerPlanRepository planRepository,
                                 SubscriptionSettingsRepository settingsRepository,
                                 SubscriptionProperties properties,
                                 PlatformTransactionManager transactionManager,
                                 PlanConstraintMigration runAfterConstraintMigration) {
        this.planRepository = planRepository;
        this.settingsRepository = settingsRepository;
        this.properties = properties;
        this.tx = new TransactionTemplate(transactionManager);
    }

    @PostConstruct
    void seed() {
        tx.executeWithoutResult(status -> {
            seedSettings();
            seedPlans();
        });
    }

    private void seedSettings() {
        if (settingsRepository.existsById(SubscriptionSettings.SINGLETON_ID)) {
            return;
        }
        Instant freeUntil = properties.getFreePeriodMonths() > 0
                ? ZonedDateTime.now(ZoneOffset.UTC).plus(Period.ofMonths(properties.getFreePeriodMonths())).toInstant()
                : null;
        settingsRepository.save(new SubscriptionSettings(
                freeUntil, properties.getFreePeriodListingLimit(), properties.getFreeListingLimit()));
        log.info("Subscription settings created: free period until {} (cap {} per seller), free listing limit {}",
                freeUntil, properties.getFreePeriodListingLimit(), properties.getFreeListingLimit());
    }

    private void seedPlans() {
        if (planRepository.count() > 0) {
            return;
        }
        plan("STARTER", "Starter", "For individual owners and new agents.", properties.getStarter(), 1);
        plan("PROFESSIONAL", "Professional", "For active agents with a growing portfolio.",
                properties.getProfessional(), 2);
        plan("AGENCY", "Agency", "For agencies and developers with many units.", properties.getAgency(), 3);
        log.info("Seeded default seller plans STARTER, PROFESSIONAL, AGENCY");
    }

    private void plan(String code, String name, String description,
                      SubscriptionProperties.PlanSeed seed, int order) {
        SellerPlan plan = new SellerPlan(code);
        plan.setName(name);
        plan.setDescription(description);
        plan.setPrice(seed.getPrice());
        plan.setListingLimit(seed.getListingLimit());
        plan.setDurationMonths(1);
        plan.setDisplayOrder(order);
        planRepository.save(plan);
    }
}
