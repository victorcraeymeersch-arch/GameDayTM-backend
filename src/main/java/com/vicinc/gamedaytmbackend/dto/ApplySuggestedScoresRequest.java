package com.vicinc.gamedaytmbackend.dto;

public record ApplySuggestedScoresRequest(
        Boolean includeOverridden,
        String reason
) {
}
