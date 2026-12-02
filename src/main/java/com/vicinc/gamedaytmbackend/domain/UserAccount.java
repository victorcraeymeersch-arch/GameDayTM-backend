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
                @Index(name = "idx_user_role_score", columnList = "role, score"),
                @Index(name = "idx_user_player_number", columnList = "player_number"),
                @Index(name = "idx_user_activation_token", columnList = "activation_token")
        }
)
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "player_number")
    private Integer playerNumber;

    @Column(nullable = false, unique = true, length = 64)
    private String username;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(length = 160)
    private String email;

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

    @Column(name = "age")
    private Integer age;

    @Column(columnDefinition = "TEXT")
    private String bio;

    @Column(name = "social_links_json", columnDefinition = "TEXT")
    private String socialLinksJson;

    @Column(name = "game_preferences_json", columnDefinition = "TEXT")
    private String gamePreferencesJson;

    @Column(nullable = false)
    private Integer score = 0;

    @Column(name = "monopoly_cash", nullable = false)
    private Integer monopolyCash = 1500;

    @Column(name = "secret_mission", columnDefinition = "TEXT")
    private String secretMission;

    @Column(name = "secret_mission_status", nullable = false, length = 32)
    private String secretMissionStatus = SecretMissionStatus.ACTIVE.name();

    @Column(name = "secret_mission_hidden")
    private Boolean secretMissionHidden = false;

    @Column(name = "allow_name_change")
    private Boolean allowNameChange = false;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "pending_activation")
    private Boolean pendingActivation = false;

    @JsonIgnore
    @Column(name = "activation_token", length = 128)
    private String activationToken;

    @Column(name = "activation_token_expires_at")
    private Instant activationTokenExpiresAt;

    @Column(name = "activated_at")
    private Instant activatedAt;

    @Column(name = "accepted_terms")
    private Boolean acceptedTerms = false;

    @Column(name = "accepted_terms_at")
    private Instant acceptedTermsAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public UserAccount() {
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
        if (this.secretMissionHidden == null) {
            this.secretMissionHidden = false;
        }
        if (this.allowNameChange == null) {
            this.allowNameChange = false;
        }
        if (this.isActive == null) {
            this.isActive = true;
        }
        if (this.pendingActivation == null) {
            this.pendingActivation = false;
        }
        if (this.acceptedTerms == null) {
            this.acceptedTerms = false;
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

    public Integer getPlayerNumber() {
        return playerNumber;
    }

    public void setPlayerNumber(Integer playerNumber) {
        this.playerNumber = playerNumber;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Integer getAge() {
        return age;
    }

    public void setAge(Integer age) {
        this.age = age;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public String getSocialLinksJson() {
        return socialLinksJson;
    }

    public void setSocialLinksJson(String socialLinksJson) {
        this.socialLinksJson = socialLinksJson;
    }

    public String getGamePreferencesJson() {
        return gamePreferencesJson;
    }

    public void setGamePreferencesJson(String gamePreferencesJson) {
        this.gamePreferencesJson = gamePreferencesJson;
    }

    public Boolean getSecretMissionHidden() {
        return Boolean.TRUE.equals(secretMissionHidden);
    }

    public void setSecretMissionHidden(Boolean secretMissionHidden) {
        this.secretMissionHidden = Boolean.TRUE.equals(secretMissionHidden);
    }

    public Boolean getAllowNameChange() {
        return Boolean.TRUE.equals(allowNameChange);
    }

    public void setAllowNameChange(Boolean allowNameChange) {
        this.allowNameChange = Boolean.TRUE.equals(allowNameChange);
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

    public Boolean getPendingActivation() {
        return Boolean.TRUE.equals(pendingActivation);
    }

    public void setPendingActivation(Boolean pendingActivation) {
        this.pendingActivation = Boolean.TRUE.equals(pendingActivation);
    }

    public String getActivationToken() {
        return activationToken;
    }

    public void setActivationToken(String activationToken) {
        this.activationToken = activationToken;
    }

    public Instant getActivationTokenExpiresAt() {
        return activationTokenExpiresAt;
    }

    public void setActivationTokenExpiresAt(Instant activationTokenExpiresAt) {
        this.activationTokenExpiresAt = activationTokenExpiresAt;
    }

    public Instant getActivatedAt() {
        return activatedAt;
    }

    public void setActivatedAt(Instant activatedAt) {
        this.activatedAt = activatedAt;
    }

    public Boolean getAcceptedTerms() {
        return Boolean.TRUE.equals(acceptedTerms);
    }

    public void setAcceptedTerms(Boolean acceptedTerms) {
        this.acceptedTerms = Boolean.TRUE.equals(acceptedTerms);
    }

    public Instant getAcceptedTermsAt() {
        return acceptedTermsAt;
    }

    public void setAcceptedTermsAt(Instant acceptedTermsAt) {
        this.acceptedTermsAt = acceptedTermsAt;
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
