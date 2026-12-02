package com.vicinc.gamedaytmbackend.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(
        name = "name_change_requests",
        indexes = {
                @Index(name = "idx_name_change_status_created", columnList = "status, created_at")
        }
)
public class NameChangeRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserAccount user;

    @Column(name = "current_display_name", nullable = false, length = 100)
    private String currentDisplayName;

    @Column(name = "requested_display_name", nullable = false, length = 100)
    private String requestedDisplayName;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(nullable = false, length = 32)
    private String status = "PENDING";

    @Column(name = "host_note", columnDefinition = "TEXT")
    private String hostNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    public NameChangeRequest() {
    }

    @PrePersist
    protected void onCreate() {
        if (this.status == null || this.status.isBlank()) {
            this.status = "PENDING";
        } else {
            this.status = this.status.trim().toUpperCase(Locale.ROOT);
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

    public UserAccount getUser() {
        return user;
    }

    public void setUser(UserAccount user) {
        this.user = user;
    }

    public String getCurrentDisplayName() {
        return currentDisplayName;
    }

    public void setCurrentDisplayName(String currentDisplayName) {
        this.currentDisplayName = currentDisplayName;
    }

    public String getRequestedDisplayName() {
        return requestedDisplayName;
    }

    public void setRequestedDisplayName(String requestedDisplayName) {
        this.requestedDisplayName = requestedDisplayName;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = (status == null || status.isBlank())
                ? "PENDING"
                : status.trim().toUpperCase(Locale.ROOT);
    }

    public String getHostNote() {
        return hostNote;
    }

    public void setHostNote(String hostNote) {
        this.hostNote = hostNote;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(Instant reviewedAt) {
        this.reviewedAt = reviewedAt;
    }
}
