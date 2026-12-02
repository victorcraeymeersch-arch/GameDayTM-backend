package com.vicinc.gamedaytmbackend.dto;

import java.util.List;
import java.util.UUID;

public record SmartPickPlayersResponse(
        List<HostUserDto> selectedPlayers,
        List<UUID> selectedPlayerIds,
        int requestedCount,
        int availablePlayerCount
) {
}
