package com.vicinc.gamedaytmbackend.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "stream_viewers",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_stream_viewer_session", columnNames = {"viewer_session_id"})
        },
        indexes = {
                @Index(name = "idx_stream_viewer_last_seen", columnList = "last_seen_at")
        }
)
public class StreamViewerHeartbeat {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "viewer_session_id", nullable = false, length = 128)
    private String viewerSessionId;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    public StreamViewerHeartbeat() {
    }

    public StreamViewerHeartbeat(String viewerSessionId, Instant lastSeenAt) {
        this.viewerSessionId = viewerSessionId;
        this.lastSeenAt = lastSeenAt;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getViewerSessionId() {
        return viewerSessionId;
    }

    public void setViewerSessionId(String viewerSessionId) {
        this.viewerSessionId = viewerSessionId;
    }

    public Instant getLastSeenAt() {
        return lastSeenAt;
    }

    public void setLastSeenAt(Instant lastSeenAt) {
        this.lastSeenAt = lastSeenAt;
    }
}
