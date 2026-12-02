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
        Integer rankInRound,
        int participantCount,
        boolean isMvp,
        Integer durationSeconds,
        Instant startedAt,
        Instant finishedAt
) {
}
