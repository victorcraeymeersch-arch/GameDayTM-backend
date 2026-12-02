package com.vicinc.gamedaytmbackend.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(
        name = "game_rounds",
        indexes = {
                @Index(name = "idx_round_status_sort", columnList = "status, sort_order")
        }
)
public class GameRound {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 64)
    private String category = RoundCategory.CUSTOM.name();

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "external_url", length = 500)
    private String externalUrl;

    @Column(name = "lobby_url", length = 500)
    private String lobbyUrl;

    @Column(name = "room_code", length = 64)
    private String roomCode;

    @Column(name = "built_in_type", nullable = false, length = 64)
    private String builtInType = BuiltInRoundType.NONE.name();

    @Column(name = "scenario_prompt", columnDefinition = "TEXT")
    private String scenarioPrompt;

    @Column(name = "points_distribution_json", columnDefinition = "TEXT")
    private String pointsDistributionJson;

    @Column(name = "config_json", columnDefinition = "TEXT")
    private String configJson;

    @Column(nullable = false, length = 32)
    private String status = RoundStatus.UPCOMING.name();

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    @Column(name = "auto_scoring_enabled")
    private Boolean autoScoringEnabled = false;

    @Column(name = "score_multiplier")
    private Integer scoreMultiplier = 1;

    @Column(name = "rules", columnDefinition = "TEXT")
    private String rules;

    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "ends_at")
    private Instant endsAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "template_id")
    private UUID templateId;

    @Column(name = "assigned_player_ids_json", columnDefinition = "TEXT")
    private String assignedPlayerIdsJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public GameRound() {
    }

    @PrePersist
    protected void onCreate() {
        applyDefaults();
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        applyDefaults();
    }

    private void applyDefaults() {
        if (this.category == null || this.category.isBlank()) {
            this.category = RoundCategory.CUSTOM.name();
        }
        if (this.builtInType == null || this.builtInType.isBlank()) {
            this.builtInType = BuiltInRoundType.NONE.name();
        }
        if (this.status == null || this.status.isBlank()) {
            this.status = RoundStatus.UPCOMING.name();
        }
        if (this.sortOrder == null) {
            this.sortOrder = 0;
        }
        if (this.autoScoringEnabled == null) {
            this.autoScoringEnabled = false;
        }
        if (this.scoreMultiplier == null || this.scoreMultiplier < 1) {
            this.scoreMultiplier = 1;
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

    public void setCategory(RoundCategory category) {
        this.category = category == null ? RoundCategory.CUSTOM.name() : category.name();
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getExternalUrl() {
        return externalUrl;
    }

    public void setExternalUrl(String externalUrl) {
        this.externalUrl = externalUrl;
    }

    public String getBuiltInType() {
        return builtInType;
    }

    public void setBuiltInType(String builtInType) {
        this.builtInType = normalizeType(builtInType, BuiltInRoundType.NONE.name());
    }

    public void setBuiltInType(BuiltInRoundType builtInType) {
        this.builtInType = builtInType == null ? BuiltInRoundType.NONE.name() : builtInType.name();
    }

    public String getScenarioPrompt() {
        return scenarioPrompt;
    }

    public void setScenarioPrompt(String scenarioPrompt) {
        this.scenarioPrompt = scenarioPrompt;
    }

    public String getConfigJson() {
        return configJson;
    }

    public void setConfigJson(String configJson) {
        this.configJson = configJson;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = normalizeType(status, RoundStatus.UPCOMING.name());
    }

    public void setStatus(RoundStatus status) {
        this.status = status == null ? RoundStatus.UPCOMING.name() : status.name();
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public Boolean getAutoScoringEnabled() {
        return Boolean.TRUE.equals(autoScoringEnabled);
    }

    public void setAutoScoringEnabled(Boolean autoScoringEnabled) {
        this.autoScoringEnabled = autoScoringEnabled != null ? autoScoringEnabled : Boolean.FALSE;
    }

    public boolean isAutoScoringEnabled() {
        return Boolean.TRUE.equals(this.autoScoringEnabled);
    }

    public Integer getScoreMultiplier() {
        return getEffectiveScoreMultiplier();
    }

    public void setScoreMultiplier(Integer scoreMultiplier) {
        this.scoreMultiplier = (scoreMultiplier == null || scoreMultiplier < 1) ? 1 : scoreMultiplier;
    }

    public int getEffectiveScoreMultiplier() {
        return (scoreMultiplier != null && scoreMultiplier >= 1) ? scoreMultiplier : 1;
    }

    public String getRules() {
        return rules;
    }

    public void setRules(String rules) {
        this.rules = rules;
    }

    public Integer getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(Integer durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public String getGameUrl() {
        return externalUrl;
    }

    public void setGameUrl(String gameUrl) {
        this.externalUrl = gameUrl;
    }

    public String getLobbyUrl() {
        return lobbyUrl;
    }

    public void setLobbyUrl(String lobbyUrl) {
        this.lobbyUrl = lobbyUrl;
    }

    public String getRoomCode() {
        return roomCode;
    }

    public void setRoomCode(String roomCode) {
        this.roomCode = roomCode;
    }

    public String getPointsDistributionJson() {
        return pointsDistributionJson;
    }

    public void setPointsDistributionJson(String pointsDistributionJson) {
        this.pointsDistributionJson = pointsDistributionJson;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public void setEndsAt(Instant endsAt) {
        this.endsAt = endsAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(Instant finishedAt) {
        this.finishedAt = finishedAt;
    }

    public UUID getTemplateId() {
        return templateId;
    }

    public void setTemplateId(UUID templateId) {
        this.templateId = templateId;
    }

    public String getAssignedPlayerIdsJson() {
        return assignedPlayerIdsJson;
    }

    public void setAssignedPlayerIdsJson(String assignedPlayerIdsJson) {
        this.assignedPlayerIdsJson = assignedPlayerIdsJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    private static String normalizeType(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }
}
