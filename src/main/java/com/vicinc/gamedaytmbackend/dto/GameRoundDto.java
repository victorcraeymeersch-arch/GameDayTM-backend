package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record GameRoundDto(
        UUID id,
        String title,
        String category,
        String description,
        String externalUrl,
        String embedUrl,
        String gameUrl,
        String lobbyUrl,
        String roomCode,
        String builtInType,
        String mode,
        String scenarioPrompt,
        String rules,
        String pointsDistributionJson,
        String configJson,
        String status,
        Integer sortOrder,
        Boolean autoScoringEnabled,
        Integer scoreMultiplier,
        Integer durationSeconds,
        Instant startedAt,
        Instant endsAt,
        Instant finishedAt,
        Long remainingSeconds,
        UUID templateId,
        List<UUID> assignedPlayerIds,
        Instant createdAt
) {
}
