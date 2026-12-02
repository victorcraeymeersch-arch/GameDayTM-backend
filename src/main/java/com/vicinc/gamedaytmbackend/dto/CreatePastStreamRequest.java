package com.vicinc.gamedaytmbackend.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;

public record CreatePastStreamRequest(
        @NotBlank(message = "Stream title is required")
        String title,
        String description,
        String platform,
        String videoUrl,
        String youtubeUrl,
        String twitchUrl,
        String thumbnailUrl,
        Integer durationSeconds,
        Boolean isLatest,
        Instant streamedAt
) {
}
