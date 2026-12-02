package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.UUID;

public record ScoreProgressionPointDto(
        Instant timestamp,
        String label,
        int pointsDelta,
        int cumulativeScore,
        int totalScore,
        UUID roundId,
        String roundTitle,
        String category,
        String source
) {
}
