package com.vicinc.gamedaytmbackend.dto;

import java.util.List;
import java.util.UUID;

public record StartRoundFromTemplateRequest(
        String title,
        String description,
        String gameUrl,
        String lobbyUrl,
        String roomCode,
        String pointsDistributionJson,
        Integer durationSeconds,
        Integer scoreMultiplier,
        Boolean autoScoringEnabled,
        Boolean deactivateOtherActiveRounds,
        String status,
        List<UUID> playerIds
) {
}
