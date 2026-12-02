package com.vicinc.gamedaytmbackend.dto;

import java.util.UUID;

public record TriggerPowerupRequest(
        UUID targetUserId,
        UUID userId,
        UUID playerId,
        Boolean isSabotage,
        String actionType,
        String powerupName,
        String name,
        String title,
        String description,
        Integer pointsDelta,
        Integer delta,
        Integer points,
        Integer monopolyDelta,
        Boolean allowNegativeMonopoly,
        String metadataJson
) {
    public UUID resolvedTargetUserId() {
        if (targetUserId != null) {
            return targetUserId;
        }
        return userId != null ? userId : playerId;
    }

    public String resolvedPowerupName() {
        if (powerupName != null && !powerupName.isBlank()) {
            return powerupName.trim();
        }
        if (name != null && !name.isBlank()) {
            return name.trim();
        }
        if (title != null && !title.isBlank()) {
            return title.trim();
        }
        return null;
    }

    public Integer resolvedPointsDelta() {
        if (pointsDelta != null) {
            return pointsDelta;
        }
        return delta != null ? delta : points;
    }
}
