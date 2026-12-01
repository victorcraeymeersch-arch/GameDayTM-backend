package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.List;

public record HostRoundLiveResponse(
        GameRoundDto round,
        List<RoundScoreDto> roundLeaderboard,
        List<RoundParticipantDto> participants,
        List<RoundSubmissionDto> submissions,
        List<RoundVoteDto> votes,
        List<VoteOptionSummaryDto> voteSummary,
        Instant serverTime
) {
}
