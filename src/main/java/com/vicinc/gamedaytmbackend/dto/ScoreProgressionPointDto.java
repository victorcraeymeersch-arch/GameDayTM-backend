package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.UUID;

public record ScoreProgressionPointDto(
        Instant timestamp,
        String label,
        int pointsDelta,
        int cumulativeScore,
        UUID roundId,
        String source
) {
}
