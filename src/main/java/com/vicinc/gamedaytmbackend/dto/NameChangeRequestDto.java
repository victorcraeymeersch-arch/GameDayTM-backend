package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.UUID;

public record NameChangeRequestDto(
        UUID id,
        UUID userId,
        String username,
        Integer playerNumber,
        String currentDisplayName,
        String requestedDisplayName,
        String reason,
        String status,
        String hostNote,
        Instant createdAt,
        Instant reviewedAt
) {
}
