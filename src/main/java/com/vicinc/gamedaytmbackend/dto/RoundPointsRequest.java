package com.vicinc.gamedaytmbackend.dto;

import java.util.List;
import java.util.UUID;

public record RoundPointsRequest(
        UUID userId,
        UUID playerId,
        Integer points,
        Integer delta,
        Integer pointsDelta,
        Double rawMetric,
        String metricLabel,
        String note,
        String reason,
        String metadataJson,
        Boolean overrideSuggested,
        Boolean applyMultiplier,
        List<BulkRoundScoresRequest.ScoreEntry> scores
) {
    public UUID resolvedUserId() {
        return userId != null ? userId : playerId;
    }

    public Integer resolvedDelta() {
        return delta != null ? delta : pointsDelta;
    }

    public String resolvedNote() {
        if (note != null && !note.isBlank()) {
            return note;
        }
        return reason;
    }
}
