package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.UUID;

public record GameRoundDto(
        UUID id,
        String title,
        String category,
        String description,
        String externalUrl,
        String embedUrl,
        String builtInType,
        String mode,
        String scenarioPrompt,
        String rules,
        String configJson,
        String status,
        Integer sortOrder,
        Boolean autoScoringEnabled,
        Integer scoreMultiplier,
        Integer durationSeconds,
        Instant startedAt,
        Instant endsAt,
        Long remainingSeconds,
        Instant createdAt
) {
}
