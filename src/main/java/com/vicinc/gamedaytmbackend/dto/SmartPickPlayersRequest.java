package com.vicinc.gamedaytmbackend.dto;

import java.util.List;
import java.util.UUID;

public record SmartPickPlayersRequest(
        Integer count,
        List<UUID> excludeUserIds,
        List<UUID> excludePlayerIds,
        Boolean prioritizeLessPlayed,
        Boolean excludeLastRound
) {
}
