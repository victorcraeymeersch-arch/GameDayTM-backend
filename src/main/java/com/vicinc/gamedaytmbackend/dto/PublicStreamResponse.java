package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PublicStreamResponse(
        List<LeaderboardEntryDto> topLeaderboard,
        List<LeaderboardEntryDto> leaderboard,
        GameRoundDto activeRound,
        List<RoundScoreDto> activeRoundStandings,
        List<VoteOptionSummaryDto> activeRoundVoteSummary,
        List<UUID> submittedUserIds,
        List<UUID> votedUserIds,
        List<UUID> completedUserIds,
        List<ActivityLogDto> highlights,
        List<ActivityLogDto> recentActivity,
        int totalPlayers,
        int activeRoundParticipants,
        long totalVotesInActiveRound,
        Instant serverTime,
        boolean isLive,
        String streamMode,
        String streamTitle,
        String streamDescription,
        String youtubeUrl,
        String twitchUrl,
        UUID activeReplayId,
        long activeViewerCount,
        long displayViewerCount,
        PastStreamDto latestStream,
        List<PastStreamDto> pastStreams
) {
}
