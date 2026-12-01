package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.List;

public record PlayerDashboardResponse(
        UserProfileDto user,
        Integer rank,
        int totalPlayers,
        GameRoundDto activeRound,
        RoundSubmissionDto mySubmission,
        List<RoundSubmissionDto> mySubmissions,
        RoundScoreDto myRoundScore,
        RoundVoteDto myVote,
        List<RoundScoreDto> activeRoundStandings,
        List<VoteOptionSummaryDto> activeRoundVoteSummary,
        List<LeaderboardEntryDto> leaderboard,
        List<ActivityLogDto> recentActivity,
        Instant expiresAt
) {
}
