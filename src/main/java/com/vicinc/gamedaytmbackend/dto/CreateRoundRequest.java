package com.vicinc.gamedaytmbackend.dto;

import com.vicinc.gamedaytmbackend.domain.BuiltInRoundType;
import com.vicinc.gamedaytmbackend.domain.RoundCategory;
import com.vicinc.gamedaytmbackend.domain.RoundStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateRoundRequest(
        @NotBlank(message = "Round title is required")
        String title,
        @NotNull(message = "Round category is required")
        RoundCategory category,
        String description,
        String externalUrl,
        BuiltInRoundType builtInType,
        String scenarioPrompt,
        RoundStatus status,
        Integer sortOrder,
        Boolean deactivateOtherActiveRounds
) {
}
