package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.List;

public record PublicRoundLiveResponse(
        GameRoundDto round,
        List<RoundScoreDto> roundLeaderboard,
        List<RoundParticipantDto> participants,
        List<RoundSubmissionDto> submissions,
        List<VoteOptionSummaryDto> voteSummary,
        long totalVotes,
        List<ActivityLogDto> recentActivity,
        Instant serverTime
) {
}
