package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.UUID;

public record GameRoundDto(
        UUID id,
        String title,
        String category,
        String description,
        String externalUrl,
        String builtInType,
        String scenarioPrompt,
        String configJson,
        String status,
        Integer sortOrder,
        Instant createdAt
) {
}
