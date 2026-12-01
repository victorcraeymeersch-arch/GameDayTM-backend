package com.vicinc.gamedaytmbackend.domain;

import jakarta.persistence.*;
import java.time.Instant;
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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RoundCategory category;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "external_url", length = 500)
    private String externalUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "built_in_type", nullable = false, length = 30)
    private BuiltInRoundType builtInType = BuiltInRoundType.NONE;

    @Column(name = "scenario_prompt", columnDefinition = "TEXT")
    private String scenarioPrompt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RoundStatus status = RoundStatus.UPCOMING;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public GameRound() {
    }

    @PrePersist
    protected void onCreate() {
        if (this.builtInType == null) {
            this.builtInType = BuiltInRoundType.NONE;
        }
        if (this.status == null) {
            this.status = RoundStatus.UPCOMING;
        }
        if (this.sortOrder == null) {
            this.sortOrder = 0;
        }
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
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

    public RoundCategory getCategory() {
        return category;
    }

    public void setCategory(RoundCategory category) {
        this.category = category;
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

    public BuiltInRoundType getBuiltInType() {
        return builtInType;
    }

    public void setBuiltInType(BuiltInRoundType builtInType) {
        this.builtInType = builtInType;
    }

    public String getScenarioPrompt() {
        return scenarioPrompt;
    }

    public void setScenarioPrompt(String scenarioPrompt) {
        this.scenarioPrompt = scenarioPrompt;
    }

    public RoundStatus getStatus() {
        return status;
    }

    public void setStatus(RoundStatus status) {
        this.status = status;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
