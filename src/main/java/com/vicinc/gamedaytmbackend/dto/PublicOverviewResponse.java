package com.vicinc.gamedaytmbackend.dto;

import java.util.List;

public record PublicOverviewResponse(
        List<LeaderboardEntryDto> leaderboard,
        GameRoundDto activeRound,
        List<GameRoundDto> rounds,
        List<ActivityLogDto> recentActivity,
        List<RoundScoreDto> activeRoundStandings,
        List<VoteOptionSummaryDto> activeRoundVoteSummary
) {
}
