package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.List;

public record PublicStreamResponse(
        List<LeaderboardEntryDto> topLeaderboard,
        GameRoundDto activeRound,
        List<RoundScoreDto> activeRoundStandings,
        List<VoteOptionSummaryDto> activeRoundVoteSummary,
        List<ActivityLogDto> highlights,
        int totalPlayers,
        int activeRoundParticipants,
        long totalVotesInActiveRound,
        Instant serverTime
) {
}
