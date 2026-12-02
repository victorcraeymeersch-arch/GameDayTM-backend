package com.vicinc.gamedaytmbackend.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.UUID;

public record CreateRoundRequest(
        @NotBlank(message = "Round title is required")
        String title,
        String category,
        String description,
        String externalUrl,
        String embedUrl,
        String gameUrl,
        String lobbyUrl,
        String roomCode,
        String builtInType,
        String mode,
        String scenarioPrompt,
        String rules,
        String pointsDistributionJson,
        String configJson,
        String status,
        Integer sortOrder,
        Boolean autoScoringEnabled,
        Integer scoreMultiplier,
        Integer durationSeconds,
        Boolean deactivateOtherActiveRounds,
        List<UUID> playerIds,
        UUID templateId,
        Boolean saveAsTemplate
) {
    public String resolvedUrl() {
        if (embedUrl != null && !embedUrl.isBlank()) {
            return embedUrl;
        }
        if (gameUrl != null && !gameUrl.isBlank()) {
            return gameUrl;
        }
        return externalUrl;
    }

    public String resolvedBuiltInType() {
        return (mode != null && !mode.isBlank()) ? mode : builtInType;
    }
}
