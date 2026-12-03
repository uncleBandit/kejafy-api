package com.pitahmzalendo.kejafy.subscription.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Startup configuration for seller billing. Prices, plans and the free
 * period live in the database and are managed by admins (see
 * AdminSubscriptionController); everything here except currency is only
 * the initial value SubscriptionBootstrap writes on the first start, when
 * those tables are empty. Changing these afterwards has no effect.
 *
 * currency stays in config because M-Pesa only takes KES: it isn't
 * something an admin should be able to flip from the API.
 *
 *   app.subscription.currency=KES
 *   app.subscription.free-period-months=6
 *   app.subscription.free-period-listing-limit=20
 *   app.subscription.free-listing-limit=2
 *   app.subscription.starter.price=1000
 *   app.subscription.starter.listing-limit=10
 *   ...
 */
@Component
@ConfigurationProperties(prefix = "app.subscription")
public class SubscriptionProperties {

    private String currency = "KES";
    private int freePeriodMonths = 6;
    private int freePeriodListingLimit = 20;
    private int freeListingLimit = 2;
    private PlanSeed starter = new PlanSeed(BigDecimal.valueOf(1000), 10);
    private PlanSeed professional = new PlanSeed(BigDecimal.valueOf(2500), 30);
    private PlanSeed agency = new PlanSeed(BigDecimal.valueOf(5000), 100);

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public int getFreePeriodMonths() {
        return freePeriodMonths;
    }

    public void setFreePeriodMonths(int freePeriodMonths) {
        this.freePeriodMonths = freePeriodMonths;
    }

    public int getFreePeriodListingLimit() {
        return freePeriodListingLimit;
    }

    public void setFreePeriodListingLimit(int freePeriodListingLimit) {
        this.freePeriodListingLimit = freePeriodListingLimit;
    }

    public int getFreeListingLimit() {
        return freeListingLimit;
    }

    public void setFreeListingLimit(int freeListingLimit) {
        this.freeListingLimit = freeListingLimit;
    }

    public PlanSeed getStarter() {
        return starter;
    }

    public void setStarter(PlanSeed starter) {
        this.starter = starter;
    }

    public PlanSeed getProfessional() {
        return professional;
    }

    public void setProfessional(PlanSeed professional) {
        this.professional = professional;
    }

    public PlanSeed getAgency() {
        return agency;
    }

    public void setAgency(PlanSeed agency) {
        this.agency = agency;
    }

    public static class PlanSeed {
        private BigDecimal price;
        private Integer listingLimit;

        public PlanSeed() {
        }

        public PlanSeed(BigDecimal price, Integer listingLimit) {
            this.price = price;
            this.listingLimit = listingLimit;
        }

        public BigDecimal getPrice() {
            return price;
        }

        public void setPrice(BigDecimal price) {
            this.price = price;
        }

        public Integer getListingLimit() {
            return listingLimit;
        }

        public void setListingLimit(Integer listingLimit) {
            this.listingLimit = listingLimit;
        }
    }
}
