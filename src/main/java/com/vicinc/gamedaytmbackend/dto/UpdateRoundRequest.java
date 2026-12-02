package com.vicinc.gamedaytmbackend.dto;

public record UpdateRoundRequest(
        String title,
        String category,
        String description,
        String externalUrl,
        String embedUrl,
        String builtInType,
        String mode,
        String scenarioPrompt,
        String rules,
        String configJson,
        String status,
        Integer sortOrder,
        Boolean autoScoringEnabled,
        Integer scoreMultiplier,
        Integer durationSeconds,
        Boolean deactivateOtherActiveRounds
) {
    public String resolvedUrl() {
        return embedUrl != null ? embedUrl : externalUrl;
    }

    public String resolvedBuiltInType() {
        return (mode != null && !mode.isBlank()) ? mode : builtInType;
    }
}
