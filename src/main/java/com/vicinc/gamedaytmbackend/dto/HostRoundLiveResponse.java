package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record HostRoundLiveResponse(
        GameRoundDto round,
        List<RoundScoreDto> roundLeaderboard,
        List<RoundParticipantDto> participants,
        List<UUID> submittedUserIds,
        List<UUID> votedUserIds,
        List<UUID> completedUserIds,
        int participatedCount,
        int totalPlayers,
        List<RoundSubmissionDto> submissions,
        List<RoundVoteDto> votes,
        List<VoteOptionSummaryDto> voteSummary,
        Instant serverTime
) {
}
