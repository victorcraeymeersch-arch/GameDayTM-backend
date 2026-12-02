package com.vicinc.gamedaytmbackend.dto;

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
        Integer monopolyCash,
        Integer activeRoundPoints,
        Integer activeRoundSuggestedPoints
) {
}
