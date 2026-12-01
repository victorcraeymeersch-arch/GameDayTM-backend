package com.vicinc.gamedaytmbackend.dto;

public record UpdateRoundRequest(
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
