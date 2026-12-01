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
        Instant expiresAt
) {
}
