package com.vicinc.gamedaytmbackend.dto;

import java.util.Map;
import java.util.UUID;

public record LeaderboardEntryDto(
        int rank,
        UUID id,
        UUID userId,
        String username,
        String displayName,
        String avatarColor,
        String badge,
        Integer score,
        Integer totalScore,
        Integer points,
        Integer monopolyCash,
        Integer activeRoundPoints,
        Integer activeRoundSuggestedPoints,
        Integer playerNumber,
        Integer age,
        String bio,
        Map<String, String> socialLinks,
        Object gamePreferences,
        Object gameExperience
) {
}
