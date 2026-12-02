package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.UUID;

public record ActivityLogDto(
        UUID id,
        UUID targetUserId,
        String targetDisplayName,
        String actionType,
        String title,
        String detail,
        Integer pointsDelta,
        Integer monopolyDelta,
        String metadataJson,
        Boolean undone,
        boolean isPowerup,
        boolean isSabotage,
        Instant createdAt
) {
}
