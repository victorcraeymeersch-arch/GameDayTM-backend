package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.UUID;

public record PlayerRoundStatDto(
        UUID roundId,
        String roundTitle,
        String category,
        String builtInType,
        String status,
        int pointsEarned,
        int points,
        int pointsDelta,
        Integer rankInRound,
        int participantCount,
        boolean isMvp,
        Integer durationSeconds,
        Instant startedAt,
        Instant finishedAt,
        Instant timestamp
) {
}
