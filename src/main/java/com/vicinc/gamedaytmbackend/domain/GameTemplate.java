package com.vicinc.gamedaytmbackend.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(
        name = "game_templates",
        indexes = {
                @Index(name = "idx_template_category", columnList = "category"),
                @Index(name = "idx_template_created", columnList = "created_at")
        }
)
public class GameTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 64)
    private String category = RoundCategory.CUSTOM.name();

    @Column(name = "built_in_type", nullable = false, length = 64)
    private String builtInType = BuiltInRoundType.NONE.name();

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "TEXT")
    private String rules;

    @Column(name = "game_url", length = 500)
    private String gameUrl;

    @Column(name = "scenario_prompt", columnDefinition = "TEXT")
    private String scenarioPrompt;

    @Column(name = "points_distribution_json", columnDefinition = "TEXT")
    private String pointsDistributionJson;

    @Column(name = "config_json", columnDefinition = "TEXT")
    private String configJson;

    @Column(name = "default_duration_seconds")
    private Integer defaultDurationSeconds;

    @Column(name = "score_multiplier")
    private Integer scoreMultiplier = 1;

    @Column(name = "auto_scoring_enabled")
    private Boolean autoScoringEnabled = false;

    @Column(length = 250)
    private String tags;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public GameTemplate() {
    }

    @PrePersist
    protected void onCreate() {
        applyDefaults();
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        applyDefaults();
        this.updatedAt = Instant.now();
    }

    private void applyDefaults() {
        if (this.category == null || this.category.isBlank()) {
            this.category = RoundCategory.CUSTOM.name();
        }
        if (this.builtInType == null || this.builtInType.isBlank()) {
            this.builtInType = BuiltInRoundType.NONE.name();
        }
        if (this.scoreMultiplier == null || this.scoreMultiplier < 1) {
            this.scoreMultiplier = 1;
        }
        if (this.autoScoringEnabled == null) {
            this.autoScoringEnabled = false;
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = normalizeType(category, RoundCategory.CUSTOM.name());
    }

    public String getBuiltInType() {
        return builtInType;
    }

    public void setBuiltInType(String builtInType) {
        this.builtInType = normalizeType(builtInType, BuiltInRoundType.NONE.name());
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getRules() {
        return rules;
    }

    public void setRules(String rules) {
        this.rules = rules;
    }

    public String getGameUrl() {
        return gameUrl;
    }

    public void setGameUrl(String gameUrl) {
        this.gameUrl = gameUrl;
    }

    public String getScenarioPrompt() {
        return scenarioPrompt;
    }

    public void setScenarioPrompt(String scenarioPrompt) {
        this.scenarioPrompt = scenarioPrompt;
    }

    public String getPointsDistributionJson() {
        return pointsDistributionJson;
    }

    public void setPointsDistributionJson(String pointsDistributionJson) {
        this.pointsDistributionJson = pointsDistributionJson;
    }

    public String getConfigJson() {
        return configJson;
    }

    public void setConfigJson(String configJson) {
        this.configJson = configJson;
    }

    public Integer getDefaultDurationSeconds() {
        return defaultDurationSeconds;
    }

    public void setDefaultDurationSeconds(Integer defaultDurationSeconds) {
        this.defaultDurationSeconds = defaultDurationSeconds;
    }

    public Integer getScoreMultiplier() {
        return (scoreMultiplier != null && scoreMultiplier >= 1) ? scoreMultiplier : 1;
    }

    public void setScoreMultiplier(Integer scoreMultiplier) {
        this.scoreMultiplier = (scoreMultiplier == null || scoreMultiplier < 1) ? 1 : scoreMultiplier;
    }

    public Boolean getAutoScoringEnabled() {
        return Boolean.TRUE.equals(autoScoringEnabled);
    }

    public void setAutoScoringEnabled(Boolean autoScoringEnabled) {
        this.autoScoringEnabled = Boolean.TRUE.equals(autoScoringEnabled);
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    private static String normalizeType(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }
}
