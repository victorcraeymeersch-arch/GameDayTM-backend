package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.UUID;

public record RoundVoteDto(
        UUID id,
        UUID roundId,
        UUID voterId,
        String voterUsername,
        String voterDisplayName,
        UUID targetUserId,
        String targetDisplayName,
        UUID submissionId,
        String choiceKey,
        String metadataJson,
        Instant createdAt
) {
}
