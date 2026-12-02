package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.UUID;

public record PastStreamDto(
        UUID id,
        String title,
        String description,
        String platform,
        String videoUrl,
        String youtubeUrl,
        String twitchUrl,
        String thumbnailUrl,
        Integer durationSeconds,
        Boolean isLatest,
        Instant streamedAt,
        Instant createdAt
) {
}
