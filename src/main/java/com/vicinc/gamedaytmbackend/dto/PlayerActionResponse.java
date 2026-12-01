package com.vicinc.gamedaytmbackend.dto;

import java.util.List;

public record PlayerActionResponse(
        String actionType,
        String message,
        boolean autoAwarded,
        Integer awardedPoints,
        RoundScoreDto roundScore,
        RoundVoteDto vote,
        RoundSubmissionDto submission,
        List<RoundScoreDto> roundLeaderboard,
        List<VoteOptionSummaryDto> voteSummary
) {
}
