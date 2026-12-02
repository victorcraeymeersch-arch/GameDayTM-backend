package com.vicinc.gamedaytmbackend.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record UpsertRoundScoreRequest(
        @NotNull(message = "userId is required")
        UUID userId,
        @NotNull(message = "points is required")
        Integer points,
        Double rawMetric,
        String metricLabel,
        String note,
        String metadataJson,
        Boolean overrideSuggested,
        Boolean applyMultiplier
) {
}
