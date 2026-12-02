package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record StreamSettingsDto(
        UUID id,
        String mode,
        boolean isLive,
        String streamTitle,
        String streamDescription,
        String youtubeUrl,
        String twitchUrl,
        UUID activeReplayId,
        long activeViewerCount,
        int viewerBoost,
        long displayViewerCount,
        PastStreamDto latestStream,
        List<PastStreamDto> pastStreams,
        Instant updatedAt
) {
}
