package com.vicinc.gamedaytmbackend.dto;

import com.vicinc.gamedaytmbackend.domain.BuiltInRoundType;
import com.vicinc.gamedaytmbackend.domain.RoundCategory;
import com.vicinc.gamedaytmbackend.domain.RoundStatus;
import java.time.Instant;
import java.util.UUID;

public record GameRoundDto(
        UUID id,
        String title,
        RoundCategory category,
        String description,
        String externalUrl,
        BuiltInRoundType builtInType,
        String scenarioPrompt,
        RoundStatus status,
        Integer sortOrder,
        Instant createdAt
) {
}
