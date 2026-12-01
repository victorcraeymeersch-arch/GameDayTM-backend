package com.vicinc.gamedaytmbackend.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateRoundRequest(
        @NotBlank(message = "Round title is required")
        String title,
        String category,
        String description,
        String externalUrl,
        String builtInType,
        String scenarioPrompt,
        String configJson,
        String status,
        Integer sortOrder,
        Boolean deactivateOtherActiveRounds
) {
}
