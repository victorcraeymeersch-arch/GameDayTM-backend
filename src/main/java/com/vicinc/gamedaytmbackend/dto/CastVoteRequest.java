package com.vicinc.gamedaytmbackend.dto;

import java.util.UUID;

public record CastVoteRequest(
        UUID targetUserId,
        UUID submissionId,
        String choiceKey,
        String metadataJson
) {
}
