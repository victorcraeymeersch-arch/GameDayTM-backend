package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.ActivityLog;
import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.RoundSubmission;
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
                user.getRole(),
                user.getAvatarColor(),
                user.getBadge(),
                user.getScore(),
                user.getMonopolyCash(),
                user.getSecretMission(),
                user.getSecretMissionStatus(),
                user.getMetadataJson()
        );
    }

    public static HostUserDto toHostUser(UserAccount user) {
        return new HostUserDto(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getRole(),
                user.getAvatarColor(),
                user.getBadge(),
                user.getScore(),
                user.getMonopolyCash(),
                user.getSecretMission(),
                user.getSecretMissionStatus(),
                user.getMetadataJson(),
                user.getIsActive(),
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
                user.getScore(),
                user.getMonopolyCash()
        );
    }

    public static GameRoundDto toGameRound(GameRound round) {
        return new GameRoundDto(
                round.getId(),
                round.getTitle(),
                round.getCategory(),
                round.getDescription(),
                round.getExternalUrl(),
                round.getBuiltInType(),
                round.getScenarioPrompt(),
                round.getConfigJson(),
                round.getStatus(),
                round.getSortOrder(),
                round.getCreatedAt()
        );
    }

    public static ActivityLogDto toActivityLog(ActivityLog log) {
        return new ActivityLogDto(
                log.getId(),
                log.getTargetUserId(),
                log.getTargetDisplayName(),
                log.getActionType(),
                log.getTitle(),
                log.getDetail(),
                log.getPointsDelta(),
                log.getMonopolyDelta(),
                log.getMetadataJson(),
                log.getCreatedAt()
        );
    }

    public static RoundSubmissionDto toSubmission(RoundSubmission submission) {
        UserAccount user = submission.getUser();
        GameRound round = submission.getRound();
        return new RoundSubmissionDto(
                submission.getId(),
                round.getId(),
                round.getTitle(),
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getAvatarColor(),
                user.getBadge(),
                submission.getContent(),
                submission.getMetadataJson(),
                submission.getPointsAwarded(),
                submission.getHostNote(),
                submission.getCreatedAt(),
                submission.getScoredAt()
        );
    }
}
