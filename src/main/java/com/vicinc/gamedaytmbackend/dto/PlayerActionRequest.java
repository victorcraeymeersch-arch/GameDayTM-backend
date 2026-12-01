package com.vicinc.gamedaytmbackend.dto;

import java.util.UUID;

public record PlayerActionRequest(
        String actionType,
        String answer,
        Double value,
        Integer reactionTimeMs,
        Integer number,
        UUID targetUserId,
        UUID submissionId,
        String choiceKey,
        String content,
        String metadataJson
) {
}
