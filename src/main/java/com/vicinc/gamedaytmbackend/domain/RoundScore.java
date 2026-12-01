package com.vicinc.gamedaytmbackend.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(
        name = "round_scores",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_round_score_round_user", columnNames = {"round_id", "user_id"})
        },
        indexes = {
                @Index(name = "idx_round_score_round_points", columnList = "round_id, points")
        }
)
public class RoundScore {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "round_id", nullable = false)
    private GameRound round;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserAccount user;

    @Column(nullable = false)
    private Integer points = 0;

    @Column(name = "suggested_points")
    private Integer suggestedPoints;

    @Column(name = "raw_metric")
    private Double rawMetric;

    @Column(name = "metric_label", length = 120)
    private String metricLabel;

    @Column(nullable = false, length = 32)
    private String status = "PENDING";

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public RoundScore() {
    }

    @PrePersist
    @PreUpdate
    protected void onTouch() {
        if (this.points == null) {
            this.points = 0;
        }
        if (this.status == null || this.status.isBlank()) {
            this.status = "PENDING";
        }
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public GameRound getRound() {
        return round;
    }

    public void setRound(GameRound round) {
        this.round = round;
    }

    public UserAccount getUser() {
        return user;
    }

    public void setUser(UserAccount user) {
        this.user = user;
    }

    public Integer getPoints() {
        return points;
    }

    public void setPoints(Integer points) {
        this.points = points != null ? points : 0;
    }

    public Integer getSuggestedPoints() {
        return suggestedPoints;
    }

    public void setSuggestedPoints(Integer suggestedPoints) {
        this.suggestedPoints = suggestedPoints;
    }

    public Double getRawMetric() {
        return rawMetric;
    }

    public void setRawMetric(Double rawMetric) {
        this.rawMetric = rawMetric;
    }

    public String getMetricLabel() {
        return metricLabel;
    }

    public void setMetricLabel(String metricLabel) {
        this.metricLabel = metricLabel;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = (status == null || status.isBlank())
                ? "PENDING"
                : status.trim().toUpperCase(Locale.ROOT);
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public String getMetadataJson() {
        return metadataJson;
    }

    public void setMetadataJson(String metadataJson) {
        this.metadataJson = metadataJson;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
