package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.UUID;

public record RoundSubmissionDto(
        UUID id,
        UUID roundId,
        String roundTitle,
        UUID userId,
        String username,
        String displayName,
        String avatarColor,
        String badge,
        String content,
        String metadataJson,
        Integer pointsAwarded,
        String hostNote,
        Instant createdAt,
        Instant scoredAt
) {
}
