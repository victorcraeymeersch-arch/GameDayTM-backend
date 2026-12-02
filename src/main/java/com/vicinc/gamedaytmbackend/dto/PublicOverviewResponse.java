package com.vicinc.gamedaytmbackend.dto;

import java.util.List;
import java.util.UUID;

public record PublicOverviewResponse(
        List<LeaderboardEntryDto> leaderboard,
        GameRoundDto activeRound,
        List<GameRoundDto> rounds,
        List<ActivityLogDto> recentActivity,
        List<RoundScoreDto> activeRoundStandings,
        List<VoteOptionSummaryDto> activeRoundVoteSummary,
        List<UUID> activeRoundSubmittedUserIds,
        List<UUID> activeRoundVotedUserIds,
        List<UUID> activeRoundCompletedUserIds
) {
}
