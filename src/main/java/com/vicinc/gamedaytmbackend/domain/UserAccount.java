package com.vicinc.gamedaytmbackend.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(
        name = "user_accounts",
        indexes = {
                @Index(name = "idx_user_username", columnList = "username", unique = true),
                @Index(name = "idx_user_role_score", columnList = "role, score")
        }
)
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 64)
    private String username;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @JsonIgnore
    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role = Role.PLAYER;

    @Column(name = "avatar_color", length = 32)
    private String avatarColor;

    @Column(length = 32)
    private String badge;

    @Column(nullable = false)
    private Integer score = 0;

    @Column(name = "monopoly_cash", nullable = false)
    private Integer monopolyCash = 1500;

    @Column(name = "secret_mission", columnDefinition = "TEXT")
    private String secretMission;

    @Column(name = "secret_mission_status", nullable = false, length = 32)
    private String secretMissionStatus = SecretMissionStatus.ACTIVE.name();

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public UserAccount() {
    }

    @PrePersist
    protected void onCreate() {
        if (this.username != null) {
            this.username = this.username.trim().toLowerCase(Locale.ROOT);
        }
        if (this.role == null) {
            this.role = Role.PLAYER;
        }
        if (this.score == null) {
            this.score = 0;
        }
        if (this.monopolyCash == null) {
            this.monopolyCash = 1500;
        }
        if (this.secretMissionStatus == null || this.secretMissionStatus.isBlank()) {
            this.secretMissionStatus = SecretMissionStatus.ACTIVE.name();
        }
        if (this.isActive == null) {
            this.isActive = true;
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

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username == null ? null : username.trim().toLowerCase(Locale.ROOT);
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public String getAvatarColor() {
        return avatarColor;
    }

    public void setAvatarColor(String avatarColor) {
        this.avatarColor = avatarColor;
    }

    public String getBadge() {
        return badge;
    }

    public void setBadge(String badge) {
        this.badge = badge;
    }

    public Integer getScore() {
        return score;
    }

    public void setScore(Integer score) {
        this.score = score;
    }

    public Integer getMonopolyCash() {
        return monopolyCash;
    }

    public void setMonopolyCash(Integer monopolyCash) {
        this.monopolyCash = monopolyCash;
    }

    public String getSecretMission() {
        return secretMission;
    }

    public void setSecretMission(String secretMission) {
        this.secretMission = secretMission;
    }

    public String getSecretMissionStatus() {
        return secretMissionStatus;
    }

    public void setSecretMissionStatus(String secretMissionStatus) {
        this.secretMissionStatus = normalizeType(secretMissionStatus, SecretMissionStatus.ACTIVE.name());
    }

    public void setSecretMissionStatus(SecretMissionStatus secretMissionStatus) {
        this.secretMissionStatus = secretMissionStatus == null
                ? SecretMissionStatus.ACTIVE.name()
                : secretMissionStatus.name();
    }

    public String getMetadataJson() {
        return metadataJson;
    }

    public void setMetadataJson(String metadataJson) {
        this.metadataJson = metadataJson;
    }

    public Boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(Boolean active) {
        isActive = active;
    }

    public boolean isActive() {
        return Boolean.TRUE.equals(this.isActive);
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
