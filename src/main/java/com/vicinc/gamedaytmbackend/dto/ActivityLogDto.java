package com.vicinc.gamedaytmbackend.dto;

import com.vicinc.gamedaytmbackend.domain.ActivityActionType;
import java.time.Instant;
import java.util.UUID;

public record ActivityLogDto(
        UUID id,
        UUID targetUserId,
        String targetDisplayName,
        ActivityActionType actionType,
        String title,
        String detail,
        Integer pointsDelta,
        Integer monopolyDelta,
        Instant createdAt
) {
}
