package com.vicinc.gamedaytmbackend.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(name = "stream_settings")
public class StreamSettings {

    public static final String DEFAULT_KEY = "DEFAULT";
    public static final String DEFAULT_YOUTUBE_URL = "https://www.youtube.com/channel/UCpWJZw_9IhkxYit9y1lpvHQ";
    public static final String DEFAULT_TWITCH_URL = "https://www.twitch.tv/vicsoffyt";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "config_key", nullable = false, unique = true, length = 32)
    private String configKey = DEFAULT_KEY;

    @Column(nullable = false, length = 32)
    private String mode = "OFFLINE_REPLAY";

    @Column(name = "stream_title", length = 200)
    private String streamTitle = "GameDay™ Weekend Stream";

    @Column(name = "stream_description", columnDefinition = "TEXT")
    private String streamDescription;

    @Column(name = "youtube_url", length = 500)
    private String youtubeUrl = DEFAULT_YOUTUBE_URL;

    @Column(name = "twitch_url", length = 500)
    private String twitchUrl = DEFAULT_TWITCH_URL;

    @Column(name = "active_replay_id")
    private UUID activeReplayId;

    @Column(name = "viewer_boost")
    private Integer viewerBoost = 0;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public StreamSettings() {
    }

    @PrePersist
    @PreUpdate
    protected void onTouch() {
        if (this.configKey == null || this.configKey.isBlank()) {
            this.configKey = DEFAULT_KEY;
        }
        if (this.mode == null || this.mode.isBlank()) {
            this.mode = "OFFLINE_REPLAY";
        } else {
            this.mode = this.mode.trim().toUpperCase(Locale.ROOT);
        }
        if (this.youtubeUrl == null || this.youtubeUrl.isBlank()) {
            this.youtubeUrl = DEFAULT_YOUTUBE_URL;
        }
        if (this.twitchUrl == null || this.twitchUrl.isBlank()) {
            this.twitchUrl = DEFAULT_TWITCH_URL;
        }
        if (this.viewerBoost == null || this.viewerBoost < 0) {
            this.viewerBoost = 0;
        }
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getConfigKey() {
        return configKey;
    }

    public void setConfigKey(String configKey) {
        this.configKey = configKey;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = (mode == null || mode.isBlank())
                ? "OFFLINE_REPLAY"
                : mode.trim().toUpperCase(Locale.ROOT);
    }

    public boolean isLive() {
        return !"OFFLINE_REPLAY".equalsIgnoreCase(this.mode) && !"OFFLINE".equalsIgnoreCase(this.mode);
    }

    public String getStreamTitle() {
        return streamTitle;
    }

    public void setStreamTitle(String streamTitle) {
        this.streamTitle = streamTitle;
    }

    public String getStreamDescription() {
        return streamDescription;
    }

    public void setStreamDescription(String streamDescription) {
        this.streamDescription = streamDescription;
    }

    public String getYoutubeUrl() {
        return youtubeUrl;
    }

    public void setYoutubeUrl(String youtubeUrl) {
        this.youtubeUrl = youtubeUrl;
    }

    public String getTwitchUrl() {
        return twitchUrl;
    }

    public void setTwitchUrl(String twitchUrl) {
        this.twitchUrl = twitchUrl;
    }

    public UUID getActiveReplayId() {
        return activeReplayId;
    }

    public void setActiveReplayId(UUID activeReplayId) {
        this.activeReplayId = activeReplayId;
    }

    public Integer getViewerBoost() {
        return viewerBoost != null ? viewerBoost : 0;
    }

    public void setViewerBoost(Integer viewerBoost) {
        this.viewerBoost = (viewerBoost == null || viewerBoost < 0) ? 0 : viewerBoost;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
