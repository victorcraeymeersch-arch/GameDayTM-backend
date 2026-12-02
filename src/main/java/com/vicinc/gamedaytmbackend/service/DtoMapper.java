package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.ActivityLog;
import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundScore;
import com.vicinc.gamedaytmbackend.domain.RoundSubmission;
import com.vicinc.gamedaytmbackend.domain.RoundVote;
import com.vicinc.gamedaytmbackend.domain.SecretMissionStatus;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.ActivityLogDto;
import com.vicinc.gamedaytmbackend.dto.GameRoundDto;
import com.vicinc.gamedaytmbackend.dto.HostUserDto;
import com.vicinc.gamedaytmbackend.dto.LeaderboardEntryDto;
import com.vicinc.gamedaytmbackend.dto.RoundScoreDto;
import com.vicinc.gamedaytmbackend.dto.RoundSubmissionDto;
import com.vicinc.gamedaytmbackend.dto.RoundVoteDto;
import com.vicinc.gamedaytmbackend.dto.UserProfileDto;
import java.time.Duration;
import java.time.Instant;

public final class DtoMapper {

    private DtoMapper() {
    }

    public static UserProfileDto toUserProfile(UserAccount user) {
        return new UserProfileDto(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getRole() != null ? user.getRole() : Role.PLAYER,
                user.getAvatarColor(),
                user.getBadge(),
                safeInt(user.getScore(), 0),
                safeInt(user.getMonopolyCash(), 0),
                user.getSecretMission(),
                nonBlankOrDefault(user.getSecretMissionStatus(), SecretMissionStatus.ACTIVE.name()),
                user.getMetadataJson()
        );
    }

    public static HostUserDto toHostUser(UserAccount user) {
        return new HostUserDto(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getRole() != null ? user.getRole() : Role.PLAYER,
                user.getAvatarColor(),
                user.getBadge(),
                safeInt(user.getScore(), 0),
                safeInt(user.getMonopolyCash(), 0),
                user.getSecretMission(),
                nonBlankOrDefault(user.getSecretMissionStatus(), SecretMissionStatus.ACTIVE.name()),
                user.getMetadataJson(),
                user.getIsActive() != null ? user.getIsActive() : Boolean.TRUE,
                user.getCreatedAt()
        );
    }

    public static LeaderboardEntryDto toLeaderboardEntry(UserAccount user, int rank) {
        return toLeaderboardEntry(user, rank, null, null);
    }

    public static LeaderboardEntryDto toLeaderboardEntry(
            UserAccount user,
            int rank,
            Integer activeRoundPoints,
            Integer activeRoundSuggestedPoints
    ) {
        return new LeaderboardEntryDto(
                rank,
                user.getId(),
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getAvatarColor(),
                user.getBadge(),
                safeInt(user.getScore(), 0),
                safeInt(user.getMonopolyCash(), 0),
                activeRoundPoints,
                activeRoundSuggestedPoints
        );
    }

    public static GameRoundDto toGameRound(GameRound round) {
        return toGameRound(round, false);
    }

    public static GameRoundDto toGameRound(GameRound round, boolean hostView) {
        String builtInType = nonBlankOrDefault(round.getBuiltInType(), "NONE");
        String status = nonBlankOrDefault(round.getStatus(), "UPCOMING");
        String url = round.getExternalUrl();
        String sanitizedConfig = RoundConfigSanitizer.sanitizeForAudience(round.getConfigJson(), status, hostView);
        Long remainingSeconds = computeRemainingSeconds(round.getEndsAt());

        return new GameRoundDto(
                round.getId(),
                round.getTitle(),
                nonBlankOrDefault(round.getCategory(), "CUSTOM"),
                round.getDescription(),
                url,
                url,
                builtInType,
                builtInType,
                round.getScenarioPrompt(),
                round.getRules(),
                sanitizedConfig,
                status,
                safeInt(round.getSortOrder(), 0),
                round.getAutoScoringEnabled() != null ? round.getAutoScoringEnabled() : Boolean.FALSE,
                round.getEffectiveScoreMultiplier(),
                round.getDurationSeconds(),
                round.getStartedAt(),
                round.getEndsAt(),
                remainingSeconds,
                round.getCreatedAt()
        );
    }

    public static ActivityLogDto toActivityLog(ActivityLog log) {
        String actionType = nonBlankOrDefault(log.getActionType(), "GENERAL");
        String title = log.getTitle();
        boolean isSabotage = "SABOTAGE_USED".equalsIgnoreCase(actionType)
                || (title != null && title.toUpperCase().startsWith("SABOTAGE:"));
        boolean isPowerup = "POWERUP_USED".equalsIgnoreCase(actionType)
                || (title != null && title.toUpperCase().startsWith("POWERUP:"));
        return new ActivityLogDto(
                log.getId(),
                log.getTargetUserId(),
                log.getTargetDisplayName(),
                actionType,
                title,
                log.getDetail(),
                safeInt(log.getPointsDelta(), 0),
                safeInt(log.getMonopolyDelta(), 0),
                log.getMetadataJson(),
                Boolean.TRUE.equals(log.getUndone()),
                isPowerup,
                isSabotage,
                log.getCreatedAt()
        );
    }

    public static RoundSubmissionDto toSubmission(RoundSubmission submission) {
        UserAccount user = submission.getUser();
        GameRound round = submission.getRound();
        return new RoundSubmissionDto(
                submission.getId(),
                round != null ? round.getId() : null,
                round != null ? round.getTitle() : null,
                user != null ? user.getId() : null,
                user != null ? user.getUsername() : null,
                user != null ? user.getDisplayName() : null,
                user != null ? user.getAvatarColor() : null,
                user != null ? user.getBadge() : null,
                submission.getContent(),
                submission.getMetadataJson(),
                submission.getPointsAwarded(),
                submission.getHostNote(),
                submission.getCreatedAt(),
                submission.getScoredAt()
        );
    }

    public static RoundScoreDto toRoundScore(RoundScore score, int rank) {
        UserAccount user = score.getUser();
        GameRound round = score.getRound();
        return new RoundScoreDto(
                rank,
                score.getId(),
                round != null ? round.getId() : null,
                user != null ? user.getId() : null,
                user != null ? user.getUsername() : null,
                user != null ? user.getDisplayName() : null,
                user != null ? user.getAvatarColor() : null,
                user != null ? user.getBadge() : null,
                safeInt(score.getPoints(), 0),
                score.getSuggestedPoints(),
                score.getRawMetric(),
                score.getMetricLabel(),
                nonBlankOrDefault(score.getStatus(), "PENDING"),
                score.getNote(),
                score.getMetadataJson(),
                score.getUpdatedAt()
        );
    }

    public static RoundVoteDto toRoundVote(RoundVote vote) {
        UserAccount voter = vote.getVoter();
        UserAccount target = vote.getTargetUser();
        GameRound round = vote.getRound();
        return new RoundVoteDto(
                vote.getId(),
                round != null ? round.getId() : null,
                voter != null ? voter.getId() : null,
                voter != null ? voter.getUsername() : null,
                voter != null ? voter.getDisplayName() : null,
                target != null ? target.getId() : null,
                target != null ? target.getDisplayName() : null,
                vote.getSubmissionId(),
                vote.getChoiceKey(),
                vote.getMetadataJson(),
                vote.getCreatedAt()
        );
    }

    private static Long computeRemainingSeconds(Instant endsAt) {
        if (endsAt == null) {
            return null;
        }
        long seconds = Duration.between(Instant.now(), endsAt).getSeconds();
        return Math.max(0L, seconds);
    }

    private static int safeInt(Integer value, int fallback) {
        return value != null ? value : fallback;
    }

    private static String nonBlankOrDefault(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }
}
