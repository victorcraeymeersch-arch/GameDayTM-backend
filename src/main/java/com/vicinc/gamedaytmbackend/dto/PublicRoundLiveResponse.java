package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PublicRoundLiveResponse(
        boolean hasActiveRound,
        String status,
        String message,
        GameRoundDto round,
        GameRoundDto activeRound,
        List<RoundScoreDto> roundLeaderboard,
        List<LeaderboardEntryDto> leaderboard,
        List<RoundParticipantDto> participants,
        List<UUID> submittedUserIds,
        List<UUID> votedUserIds,
        List<UUID> completedUserIds,
        int participatedCount,
        int totalPlayers,
        List<RoundSubmissionDto> submissions,
        List<VoteOptionSummaryDto> voteSummary,
        long totalVotes,
        List<ActivityLogDto> recentActivity,
        Instant serverTime
) {
}
