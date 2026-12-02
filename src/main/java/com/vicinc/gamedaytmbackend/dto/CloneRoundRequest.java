package com.vicinc.gamedaytmbackend.dto;

import java.util.List;
import java.util.UUID;

public record CloneRoundRequest(
        String title,
        String gameUrl,
        String lobbyUrl,
        String roomCode,
        String pointsDistributionJson,
        Integer durationSeconds,
        Integer scoreMultiplier,
        Boolean deactivateOtherActiveRounds,
        String status,
        List<UUID> playerIds
) {
}
