package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.UUID;

public record RoundScoreDto(
        int rank,
        UUID id,
        UUID roundId,
        UUID userId,
        String username,
        String displayName,
        String avatarColor,
        String badge,
        Integer points,
        Integer playerTotalScore,
        Integer suggestedPoints,
        Double rawMetric,
        String metricLabel,
        String status,
        String note,
        String metadataJson,
        Instant updatedAt
) {
}
