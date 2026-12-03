package com.pitahmzalendo.kejafy.config.schema;

import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityManagerFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Hibernate creates enum columns with a CHECK constraint listing the enum's
 * values, and ddl-auto=update never changes or drops an existing one.
 * The plan column on subscriptions and payment_transactions used to be an
 * enum; it now holds admin-defined plan codes, so any old
 * plan IN ('MONTHLY', ...) check would reject a new plan.
 *
 * On startup this:
 *  - drops every such plan check constraint (they all list MONTHLY);
 *  - drops NOT NULL on payment_transactions.plan, which is empty for
 *    featured-listing payments.
 * It's idempotent: once it has run, there's nothing left to change.
 * Injecting the EntityManagerFactory makes it run after Hibernate's schema
 * update, and @PostConstruct runs it before the web server takes traffic.
 *
 * Remove this class once every environment has started up with it.
 */
@Component
public class PlanConstraintMigration {

    private static final Logger log = LoggerFactory.getLogger(PlanConstraintMigration.class);

    private static final String FIND_STALE = """
            SELECT rel.relname AS table_name, con.conname AS constraint_name
            FROM pg_constraint con
            JOIN pg_class rel ON rel.oid = con.conrelid
            JOIN pg_namespace ns ON ns.oid = rel.relnamespace
            WHERE con.contype = 'c'
              AND ns.nspname = current_schema()
              AND rel.relname IN ('subscriptions', 'payment_transactions')
              AND pg_get_constraintdef(con.oid) LIKE '%MONTHLY%'
            """;

    private static final String PLAN_NOT_NULL = """
            SELECT count(*) FROM information_schema.columns
            WHERE table_schema = current_schema()
              AND table_name = 'payment_transactions'
              AND column_name = 'plan'
              AND is_nullable = 'NO'
            """;

    private final JdbcTemplate jdbc;

    public PlanConstraintMigration(JdbcTemplate jdbc, EntityManagerFactory schemaReady) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    void dropStalePlanConstraints() {
        List<Map<String, Object>> stale = jdbc.queryForList(FIND_STALE);
        for (Map<String, Object> row : stale) {
            String table = (String) row.get("table_name");
            String constraint = (String) row.get("constraint_name");
            // Names come from pg_catalog, not user input; quoted as identifiers anyway.
            jdbc.execute("ALTER TABLE \"" + table + "\" DROP CONSTRAINT \"" + constraint + "\"");
            log.info("Dropped stale plan check constraint {} on {}", constraint, table);
        }
        Integer notNull = jdbc.queryForObject(PLAN_NOT_NULL, Integer.class);
        if (notNull != null && notNull > 0) {
            jdbc.execute("ALTER TABLE payment_transactions ALTER COLUMN plan DROP NOT NULL");
            log.info("Dropped NOT NULL on payment_transactions.plan (featured-listing payments have no plan)");
        }
    }
}
