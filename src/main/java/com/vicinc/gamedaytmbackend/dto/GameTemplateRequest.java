package com.vicinc.gamedaytmbackend.dto;

import jakarta.validation.constraints.NotBlank;

public record GameTemplateRequest(
        @NotBlank(message = "Template title is required")
        String title,
        String category,
        String builtInType,
        String mode,
        String description,
        String rules,
        String gameUrl,
        String externalUrl,
        String embedUrl,
        String scenarioPrompt,
        String pointsDistributionJson,
        String configJson,
        Integer defaultDurationSeconds,
        Integer scoreMultiplier,
        Boolean autoScoringEnabled,
        String tags
) {
    public String resolvedUrl() {
        if (gameUrl != null && !gameUrl.isBlank()) {
            return gameUrl;
        }
        if (embedUrl != null && !embedUrl.isBlank()) {
            return embedUrl;
        }
        return externalUrl;
    }

    public String resolvedBuiltInType() {
        return (mode != null && !mode.isBlank()) ? mode : builtInType;
    }
}
