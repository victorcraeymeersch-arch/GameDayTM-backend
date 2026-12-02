package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record PublicPlayerStatsResponse(
        UUID id,
        UUID userId,
        Integer playerNumber,
        String username,
        String displayName,
        String avatarColor,
        String badge,
        Integer rank,
        int totalPlayers,
        Integer score,
        Integer totalScore,
        Integer points,
        Integer age,
        String bio,
        Map<String, String> socialLinks,
        Object gamePreferences,
        Object gameExperience,
        int roundsPlayed,
        int mvpCount,
        int winsCount,
        int bestRoundPoints,
        double averageRoundPoints,
        List<ScoreProgressionPointDto> scoreProgression,
        List<ScoreProgressionPointDto> scoreHistory,
        List<PlayerRoundStatDto> roundHistory,
        List<PlayerRoundStatDto> roundBreakdown,
        Instant createdAt
) {
}
