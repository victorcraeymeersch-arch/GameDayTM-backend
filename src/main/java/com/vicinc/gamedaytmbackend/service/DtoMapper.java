package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.ActivityLog;
import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.GameTemplate;
import com.vicinc.gamedaytmbackend.domain.NameChangeRequest;
import com.vicinc.gamedaytmbackend.domain.PastStream;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundScore;
import com.vicinc.gamedaytmbackend.domain.RoundSubmission;
import com.vicinc.gamedaytmbackend.domain.RoundVote;
import com.vicinc.gamedaytmbackend.domain.SecretMissionStatus;
import com.vicinc.gamedaytmbackend.domain.StreamSettings;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.ActivityLogDto;
import com.vicinc.gamedaytmbackend.dto.GameRoundDto;
import com.vicinc.gamedaytmbackend.dto.GameTemplateDto;
import com.vicinc.gamedaytmbackend.dto.HostUserDto;
import com.vicinc.gamedaytmbackend.dto.LeaderboardEntryDto;
import com.vicinc.gamedaytmbackend.dto.NameChangeRequestDto;
import com.vicinc.gamedaytmbackend.dto.PastStreamDto;
import com.vicinc.gamedaytmbackend.dto.RoundScoreDto;
import com.vicinc.gamedaytmbackend.dto.RoundSubmissionDto;
import com.vicinc.gamedaytmbackend.dto.RoundVoteDto;
import com.vicinc.gamedaytmbackend.dto.StreamSettingsDto;
import com.vicinc.gamedaytmbackend.dto.UserProfileDto;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class DtoMapper {

    private DtoMapper() {
    }

    public static UserProfileDto toUserProfile(UserAccount user) {
        Map<String, String> socialLinks = JsonProfileHelper.parseSocialLinks(user.getSocialLinksJson());
        Object gamePrefs = JsonProfileHelper.parseGamePreferences(user.getGamePreferencesJson());
        int totalScore = safeInt(user.getScore(), 0);
        return new UserProfileDto(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getRole() != null ? user.getRole() : Role.PLAYER,
                user.getAvatarColor(),
                user.getBadge(),
                totalScore,
                totalScore,
                totalScore,
                safeInt(user.getMonopolyCash(), 0),
                user.getSecretMission(),
                nonBlankOrDefault(user.getSecretMissionStatus(), SecretMissionStatus.ACTIVE.name()),
                user.getMetadataJson(),
                user.getPlayerNumber(),
                user.getEmail(),
                user.getAge(),
                user.getBio(),
                socialLinks,
                gamePrefs,
                gamePrefs,
                user.getAllowNameChange(),
                user.getSecretMissionHidden(),
                user.getAcceptedTerms()
        );
    }

    public static HostUserDto toHostUser(UserAccount user) {
        return toHostUser(user, null, null, null);
    }

    public static HostUserDto toHostUser(
            UserAccount user,
            String emailStatus,
            String emailMessage,
            String activationUrl
    ) {
        Map<String, String> socialLinks = JsonProfileHelper.parseSocialLinks(user.getSocialLinksJson());
        Object gamePrefs = JsonProfileHelper.parseGamePreferences(user.getGamePreferencesJson());
        int totalScore = safeInt(user.getScore(), 0);
        return new HostUserDto(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getRole() != null ? user.getRole() : Role.PLAYER,
                user.getAvatarColor(),
                user.getBadge(),
                totalScore,
                totalScore,
                totalScore,
                safeInt(user.getMonopolyCash(), 0),
                user.getSecretMission(),
                nonBlankOrDefault(user.getSecretMissionStatus(), SecretMissionStatus.ACTIVE.name()),
                user.getMetadataJson(),
                user.getIsActive() != null ? user.getIsActive() : Boolean.TRUE,
                user.getCreatedAt(),
                user.getPlayerNumber(),
                user.getEmail(),
                user.getAge(),
                user.getBio(),
                socialLinks,
                gamePrefs,
                user.getAllowNameChange(),
                user.getSecretMissionHidden(),
                user.getPendingActivation(),
                user.getAcceptedTerms(),
                user.getActivatedAt(),
                emailStatus,
                emailMessage,
                activationUrl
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
        Map<String, String> socialLinks = JsonProfileHelper.parseSocialLinks(user.getSocialLinksJson());
        Object gamePrefs = JsonProfileHelper.parseGamePreferences(user.getGamePreferencesJson());
        int totalScore = safeInt(user.getScore(), 0);
        return new LeaderboardEntryDto(
                rank,
                user.getId(),
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getAvatarColor(),
                user.getBadge(),
                totalScore,
                totalScore,
                totalScore,
                safeInt(user.getMonopolyCash(), 0),
                activeRoundPoints,
                activeRoundSuggestedPoints,
                user.getPlayerNumber(),
                user.getAge(),
                user.getBio(),
                socialLinks,
                gamePrefs,
                gamePrefs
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
                url,
                round.getLobbyUrl(),
                round.getRoomCode(),
                builtInType,
                builtInType,
                round.getScenarioPrompt(),
                round.getRules(),
                round.getPointsDistributionJson(),
                sanitizedConfig,
                status,
                safeInt(round.getSortOrder(), 0),
                round.getAutoScoringEnabled() != null ? round.getAutoScoringEnabled() : Boolean.FALSE,
                round.getEffectiveScoreMultiplier(),
                round.getDurationSeconds(),
                round.getStartedAt(),
                round.getEndsAt(),
                round.getFinishedAt(),
                remainingSeconds,
                round.getTemplateId(),
                JsonProfileHelper.parseUuidList(round.getAssignedPlayerIdsJson()),
                round.getCreatedAt()
        );
    }

    public static GameTemplateDto toGameTemplate(GameTemplate template) {
        return new GameTemplateDto(
                template.getId(),
                template.getTitle(),
                nonBlankOrDefault(template.getCategory(), "CUSTOM"),
                nonBlankOrDefault(template.getBuiltInType(), "NONE"),
                template.getDescription(),
                template.getRules(),
                template.getGameUrl(),
                template.getScenarioPrompt(),
                template.getPointsDistributionJson(),
                template.getConfigJson(),
                template.getDefaultDurationSeconds(),
                template.getScoreMultiplier(),
                template.getAutoScoringEnabled(),
                template.getTags(),
                template.getCreatedAt(),
                template.getUpdatedAt()
        );
    }

    public static PastStreamDto toPastStream(PastStream stream) {
        return new PastStreamDto(
                stream.getId(),
                stream.getTitle(),
                stream.getDescription(),
                nonBlankOrDefault(stream.getPlatform(), "YOUTUBE"),
                stream.getVideoUrl(),
                stream.getYoutubeUrl(),
                stream.getTwitchUrl(),
                stream.getThumbnailUrl(),
                stream.getDurationSeconds(),
                stream.getIsLatest(),
                stream.getStreamedAt(),
                stream.getCreatedAt()
        );
    }

    public static StreamSettingsDto toStreamSettings(
            StreamSettings settings,
            long activeViewerCount,
            PastStreamDto latestStream,
            List<PastStreamDto> pastStreams
    ) {
        int boost = safeInt(settings.getViewerBoost(), 0);
        return new StreamSettingsDto(
                settings.getId(),
                nonBlankOrDefault(settings.getMode(), "OFFLINE_REPLAY"),
                settings.isLive(),
                settings.getStreamTitle(),
                settings.getStreamDescription(),
                settings.getYoutubeUrl(),
                settings.getTwitchUrl(),
                settings.getActiveReplayId(),
                activeViewerCount,
                boost,
                activeViewerCount + boost,
                latestStream,
                pastStreams,
                settings.getUpdatedAt()
        );
    }

    public static NameChangeRequestDto toNameChangeRequest(NameChangeRequest request) {
        UserAccount user = request.getUser();
        return new NameChangeRequestDto(
                request.getId(),
                user != null ? user.getId() : null,
                user != null ? user.getUsername() : null,
                user != null ? user.getPlayerNumber() : null,
                request.getCurrentDisplayName(),
                request.getRequestedDisplayName(),
                request.getReason(),
                nonBlankOrDefault(request.getStatus(), "PENDING"),
                request.getHostNote(),
                request.getCreatedAt(),
                request.getReviewedAt()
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
        Integer playerTotalScore = user != null ? safeInt(user.getScore(), 0) : null;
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
                playerTotalScore,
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
