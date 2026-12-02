package com.vicinc.gamedaytmbackend.dto;

public record SmartPickGameRequest(
        Integer excludeLastN,
        String themeMode,
        String category,
        String tags,
        Boolean ignoreHistory
) {
}
