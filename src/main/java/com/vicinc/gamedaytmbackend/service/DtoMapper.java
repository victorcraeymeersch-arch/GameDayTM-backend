package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.ActivityLog;
import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundSubmission;
import com.vicinc.gamedaytmbackend.domain.SecretMissionStatus;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.ActivityLogDto;
import com.vicinc.gamedaytmbackend.dto.GameRoundDto;
import com.vicinc.gamedaytmbackend.dto.HostUserDto;
import com.vicinc.gamedaytmbackend.dto.LeaderboardEntryDto;
import com.vicinc.gamedaytmbackend.dto.RoundSubmissionDto;
import com.vicinc.gamedaytmbackend.dto.UserProfileDto;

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
        return new LeaderboardEntryDto(
                rank,
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getAvatarColor(),
                user.getBadge(),
                safeInt(user.getScore(), 0),
                safeInt(user.getMonopolyCash(), 0)
        );
    }

    public static GameRoundDto toGameRound(GameRound round) {
        return new GameRoundDto(
                round.getId(),
                round.getTitle(),
                nonBlankOrDefault(round.getCategory(), "CUSTOM"),
                round.getDescription(),
                round.getExternalUrl(),
                nonBlankOrDefault(round.getBuiltInType(), "NONE"),
                round.getScenarioPrompt(),
                round.getConfigJson(),
                nonBlankOrDefault(round.getStatus(), "UPCOMING"),
                safeInt(round.getSortOrder(), 0),
                round.getCreatedAt()
        );
    }

    public static ActivityLogDto toActivityLog(ActivityLog log) {
        return new ActivityLogDto(
                log.getId(),
                log.getTargetUserId(),
                log.getTargetDisplayName(),
                nonBlankOrDefault(log.getActionType(), "GENERAL"),
                log.getTitle(),
                log.getDetail(),
                safeInt(log.getPointsDelta(), 0),
                safeInt(log.getMonopolyDelta(), 0),
                log.getMetadataJson(),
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

    private static int safeInt(Integer value, int fallback) {
        return value != null ? value : fallback;
    }

    private static String nonBlankOrDefault(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }
}
