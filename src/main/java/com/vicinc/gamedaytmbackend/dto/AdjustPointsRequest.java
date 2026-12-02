package com.vicinc.gamedaytmbackend.dto;

import java.util.UUID;

public record AdjustPointsRequest(
        UUID userId,
        UUID playerId,
        Integer delta,
        Integer pointsDelta,
        Integer points,
        Integer amount,
        String reason,
        String note,
        String metadataJson
) {
    public UUID resolvedUserId() {
        return userId != null ? userId : playerId;
    }

    public Integer resolvedDelta() {
        if (delta != null) {
            return delta;
        }
        if (pointsDelta != null) {
            return pointsDelta;
        }
        if (points != null) {
            return points;
        }
        return amount;
    }

    public String resolvedReason() {
        if (reason != null && !reason.isBlank()) {
            return reason.trim();
        }
        if (note != null && !note.isBlank()) {
            return note.trim();
        }
        return "Punten aangepast door Host";
    }
}
