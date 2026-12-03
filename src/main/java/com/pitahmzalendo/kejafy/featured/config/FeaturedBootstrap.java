package com.pitahmzalendo.kejafy.featured.config;

import com.pitahmzalendo.kejafy.featured.entity.FeaturedPackage;
import com.pitahmzalendo.kejafy.featured.repository.FeaturedPackageRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;

/**
 * Creates two starter featured packages the first time the app runs
 * against an empty featured_packages table, so there is something to
 * sell on day one. Admins change prices, add or deactivate packages
 * from then on (AdminFeaturedController); this never runs again once
 * any package exists.
 */
@Component
public class FeaturedBootstrap {

    private static final Logger log = LoggerFactory.getLogger(FeaturedBootstrap.class);

    private final FeaturedPackageRepository repository;
    private final TransactionTemplate tx;

    public FeaturedBootstrap(FeaturedPackageRepository repository, PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.tx = new TransactionTemplate(transactionManager);
    }

    @PostConstruct
    void seed() {
        tx.executeWithoutResult(status -> {
            if (repository.count() > 0) {
                return;
            }
            save("FEATURED_7D", "Featured for 7 days", 7, 500, 1);
            save("FEATURED_30D", "Featured for 30 days", 30, 1500, 2);
            log.info("Seeded default featured packages FEATURED_7D, FEATURED_30D");
        });
    }

    private void save(String code, String name, int days, int price, int order) {
        FeaturedPackage pkg = new FeaturedPackage(code);
        pkg.setName(name);
        pkg.setDescription("Shown at the top of the feed and search, with a Featured badge.");
        pkg.setDurationDays(days);
        pkg.setPrice(BigDecimal.valueOf(price));
        pkg.setDisplayOrder(order);
        repository.save(pkg);
    }
}
