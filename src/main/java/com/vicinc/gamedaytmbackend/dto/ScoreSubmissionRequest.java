package com.vicinc.gamedaytmbackend.dto;

import jakarta.validation.constraints.NotNull;

public record ScoreSubmissionRequest(
        @NotNull(message = "pointsAwarded is required")
        Integer pointsAwarded,
        String hostNote,
        String metadataJson
) {
}
