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
        safeUpdate(
                "UPDATE user_accounts SET allow_name_change = false WHERE allow_name_change IS NULL",
                "backfill user_accounts.allow_name_change"
        );
        safeUpdate(
                "UPDATE user_accounts SET secret_mission_hidden = false WHERE secret_mission_hidden IS NULL",
                "backfill user_accounts.secret_mission_hidden"
        );
        safeUpdate(
                "UPDATE user_accounts SET pending_activation = false WHERE pending_activation IS NULL",
                "backfill user_accounts.pending_activation"
        );
        safeUpdate(
                "UPDATE user_accounts SET accepted_terms = false WHERE accepted_terms IS NULL",
                "backfill user_accounts.accepted_terms"
        );
        safeUpdate(
                "UPDATE user_accounts SET score = 0 WHERE score IS NULL",
                "backfill user_accounts.score"
        );
        safeUpdate(
                "UPDATE user_accounts SET monopoly_cash = 1500 WHERE monopoly_cash IS NULL",
                "backfill user_accounts.monopoly_cash"
        );
        safeUpdate(
                "UPDATE user_accounts SET is_active = true WHERE is_active IS NULL AND (pending_activation IS NULL OR pending_activation = false)",
                "backfill user_accounts.is_active"
        );
        safeUpdate(
                "UPDATE round_scores SET points = 0 WHERE points IS NULL",
                "backfill round_scores.points"
        );
        backfillPlayerNumbers();
    }

    private void backfillPlayerNumbers() {
        try {
            Integer maxNum = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(MAX(player_number), 0) FROM user_accounts WHERE role = 'PLAYER'",
                    Integer.class
            );
            int nextNum = (maxNum != null ? maxNum : 0) + 1;
            var missingIds = jdbcTemplate.queryForList(
                    "SELECT id FROM user_accounts WHERE role = 'PLAYER' AND player_number IS NULL ORDER BY created_at ASC, username ASC",
                    Object.class
            );
            int updated = 0;
            for (Object idObj : missingIds) {
                updated += jdbcTemplate.update(
                        "UPDATE user_accounts SET player_number = ? WHERE id = ?",
                        nextNum++,
                        idObj
                );
            }
            if (updated > 0) {
                log.info("Schema compatibility assigned player_number to {} existing player(s)", updated);
            }
        } catch (Exception ex) {
            log.warn("Schema compatibility step 'backfill player_number' skipped: {}", ex.getMessage());
        }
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
