package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PlayerDashboardResponse(
        UserProfileDto user,
        Integer score,
        Integer totalScore,
        Integer rank,
        int totalPlayers,
        GameRoundDto activeRound,
        RoundSubmissionDto mySubmission,
        List<RoundSubmissionDto> mySubmissions,
        RoundScoreDto myRoundScore,
        RoundVoteDto myVote,
        List<RoundScoreDto> activeRoundStandings,
        List<VoteOptionSummaryDto> activeRoundVoteSummary,
        List<UUID> submittedUserIds,
        List<UUID> votedUserIds,
        List<UUID> completedUserIds,
        List<LeaderboardEntryDto> leaderboard,
        List<ActivityLogDto> recentActivity,
        Instant expiresAt,
        List<ScoreProgressionPointDto> scoreProgression,
        List<ScoreProgressionPointDto> scoreHistory,
        List<PlayerRoundStatDto> roundHistory,
        List<PlayerRoundStatDto> roundBreakdown,
        NameChangeRequestDto pendingNameChangeRequest
) {
}
