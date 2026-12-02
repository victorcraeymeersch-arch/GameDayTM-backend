package com.vicinc.gamedaytmbackend.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Ensures newly introduced nullable migration columns on existing PostgreSQL/H2 tables
 * are backfilled with safe defaults on startup before DatabaseSeeder or API requests run.
 */
@Component
@Order(0)
public class SchemaCompatibilityRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaCompatibilityRunner.class);

    private final JdbcTemplate jdbcTemplate;

    public SchemaCompatibilityRunner(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        safeUpdate(
                "UPDATE game_rounds SET auto_scoring_enabled = false WHERE auto_scoring_enabled IS NULL",
                "backfill game_rounds.auto_scoring_enabled"
        );
        safeUpdate(
                "UPDATE game_rounds SET score_multiplier = 1 WHERE score_multiplier IS NULL OR score_multiplier < 1",
                "backfill game_rounds.score_multiplier"
        );
        safeUpdate(
                "UPDATE activity_logs SET undone = false WHERE undone IS NULL",
                "backfill activity_logs.undone"
        );
    }

    private void safeUpdate(String sql, String label) {
        try {
            int updated = jdbcTemplate.update(sql);
            if (updated > 0) {
                log.info("Schema compatibility {} updated {} row(s)", label, updated);
            }
        } catch (Exception ex) {
            log.warn("Schema compatibility step '{}' skipped: {}", label, ex.getMessage());
        }
    }
}
