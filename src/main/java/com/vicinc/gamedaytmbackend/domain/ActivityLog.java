package com.vicinc.gamedaytmbackend.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(
        name = "activity_logs",
        indexes = {
                @Index(name = "idx_activity_created_at", columnList = "created_at")
        }
)
public class ActivityLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "target_user_id")
    private UUID targetUserId;

    @Column(name = "target_display_name", length = 100)
    private String targetDisplayName;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType = ActivityActionType.GENERAL.name();

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String detail;

    @Column(name = "points_delta", nullable = false)
    private Integer pointsDelta = 0;

    @Column(name = "monopoly_delta", nullable = false)
    private Integer monopolyDelta = 0;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "undone")
    private Boolean undone = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public ActivityLog() {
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
        if (this.actionType == null || this.actionType.isBlank()) {
            this.actionType = ActivityActionType.GENERAL.name();
        }
        if (this.pointsDelta == null) {
            this.pointsDelta = 0;
        }
        if (this.monopolyDelta == null) {
            this.monopolyDelta = 0;
        }
        if (this.undone == null) {
            this.undone = false;
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getTargetUserId() {
        return targetUserId;
    }

    public void setTargetUserId(UUID targetUserId) {
        this.targetUserId = targetUserId;
    }

    public String getTargetDisplayName() {
        return targetDisplayName;
    }

    public void setTargetDisplayName(String targetDisplayName) {
        this.targetDisplayName = targetDisplayName;
    }

    public String getActionType() {
        return actionType;
    }

    public void setActionType(String actionType) {
        if (actionType == null || actionType.isBlank()) {
            this.actionType = ActivityActionType.GENERAL.name();
        } else {
            this.actionType = actionType.trim().toUpperCase(Locale.ROOT);
        }
    }

    public void setActionType(ActivityActionType actionType) {
        this.actionType = actionType == null ? ActivityActionType.GENERAL.name() : actionType.name();
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDetail() {
        return detail;
    }

    public void setDetail(String detail) {
        this.detail = detail;
    }

    public Integer getPointsDelta() {
        return pointsDelta;
    }

    public void setPointsDelta(Integer pointsDelta) {
        this.pointsDelta = pointsDelta;
    }

    public Integer getMonopolyDelta() {
        return monopolyDelta;
    }

    public void setMonopolyDelta(Integer monopolyDelta) {
        this.monopolyDelta = monopolyDelta;
    }

    public String getMetadataJson() {
        return metadataJson;
    }

    public void setMetadataJson(String metadataJson) {
        this.metadataJson = metadataJson;
    }

    public Boolean getUndone() {
        return undone;
    }

    public void setUndone(Boolean undone) {
        this.undone = undone != null ? undone : Boolean.FALSE;
    }

    public boolean isUndone() {
        return Boolean.TRUE.equals(this.undone);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
