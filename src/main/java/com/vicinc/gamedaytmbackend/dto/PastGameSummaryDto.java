package com.vicinc.gamedaytmbackend.dto;

import java.util.List;

public record PastGameSummaryDto(
        GameRoundDto round,
        Integer durationSeconds,
        RoundScoreDto roundMvp,
        List<RoundScoreDto> roundLeaderboard,
        int participantCount
) {
}
