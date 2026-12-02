package com.vicinc.gamedaytmbackend.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(
        name = "past_streams",
        indexes = {
                @Index(name = "idx_past_streams_streamed_at", columnList = "streamed_at")
        }
)
public class PastStream {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 32)
    private String platform = "YOUTUBE";

    @Column(name = "video_url", length = 500)
    private String videoUrl;

    @Column(name = "youtube_url", length = 500)
    private String youtubeUrl;

    @Column(name = "twitch_url", length = 500)
    private String twitchUrl;

    @Column(name = "thumbnail_url", length = 500)
    private String thumbnailUrl;

    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    @Column(name = "is_latest")
    private Boolean isLatest = false;

    @Column(name = "streamed_at", nullable = false)
    private Instant streamedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public PastStream() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.platform == null || this.platform.isBlank()) {
            this.platform = "YOUTUBE";
        } else {
            this.platform = this.platform.trim().toUpperCase(Locale.ROOT);
        }
        if (this.isLatest == null) {
            this.isLatest = false;
        }
        if (this.streamedAt == null) {
            this.streamedAt = now;
        }
        if (this.createdAt == null) {
            this.createdAt = now;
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

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getPlatform() {
        return platform;
    }

    public void setPlatform(String platform) {
        this.platform = (platform == null || platform.isBlank())
                ? "YOUTUBE"
                : platform.trim().toUpperCase(Locale.ROOT);
    }

    public String getVideoUrl() {
        return videoUrl;
    }

    public void setVideoUrl(String videoUrl) {
        this.videoUrl = videoUrl;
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

    public String getThumbnailUrl() {
        return thumbnailUrl;
    }

    public void setThumbnailUrl(String thumbnailUrl) {
        this.thumbnailUrl = thumbnailUrl;
    }

    public Integer getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(Integer durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public Boolean getIsLatest() {
        return Boolean.TRUE.equals(isLatest);
    }

    public void setIsLatest(Boolean latest) {
        isLatest = Boolean.TRUE.equals(latest);
    }

    public Instant getStreamedAt() {
        return streamedAt;
    }

    public void setStreamedAt(Instant streamedAt) {
        this.streamedAt = streamedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
