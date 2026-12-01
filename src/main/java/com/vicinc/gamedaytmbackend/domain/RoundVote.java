package com.vicinc.gamedaytmbackend.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "round_votes",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_round_vote_round_voter", columnNames = {"round_id", "voter_id"})
        },
        indexes = {
                @Index(name = "idx_round_vote_round_choice", columnList = "round_id, choice_key")
        }
)
public class RoundVote {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "round_id", nullable = false)
    private GameRound round;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voter_id", nullable = false)
    private UserAccount voter;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_user_id")
    private UserAccount targetUser;

    @Column(name = "submission_id")
    private UUID submissionId;

    @Column(name = "choice_key", length = 150)
    private String choiceKey;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public RoundVote() {
    }

    @PrePersist
    protected void onCreate() {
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

    public GameRound getRound() {
        return round;
    }

    public void setRound(GameRound round) {
        this.round = round;
    }

    public UserAccount getVoter() {
        return voter;
    }

    public void setVoter(UserAccount voter) {
        this.voter = voter;
    }

    public UserAccount getTargetUser() {
        return targetUser;
    }

    public void setTargetUser(UserAccount targetUser) {
        this.targetUser = targetUser;
    }

    public UUID getSubmissionId() {
        return submissionId;
    }

    public void setSubmissionId(UUID submissionId) {
        this.submissionId = submissionId;
    }

    public String getChoiceKey() {
        return choiceKey;
    }

    public void setChoiceKey(String choiceKey) {
        this.choiceKey = choiceKey;
    }

    public String getMetadataJson() {
        return metadataJson;
    }

    public void setMetadataJson(String metadataJson) {
        this.metadataJson = metadataJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
