package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.UUID;

public record GameTemplateDto(
        UUID id,
        String title,
        String category,
        String builtInType,
        String description,
        String rules,
        String gameUrl,
        String scenarioPrompt,
        String pointsDistributionJson,
        String configJson,
        Integer defaultDurationSeconds,
        Integer scoreMultiplier,
        Boolean autoScoringEnabled,
        String tags,
        Instant createdAt,
        Instant updatedAt
) {
}
