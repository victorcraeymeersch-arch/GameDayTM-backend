package com.vicinc.gamedaytmbackend.dto;

import com.vicinc.gamedaytmbackend.domain.BuiltInRoundType;
import com.vicinc.gamedaytmbackend.domain.RoundCategory;
import com.vicinc.gamedaytmbackend.domain.RoundStatus;

public record UpdateRoundRequest(
        String title,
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
