package com.vicinc.gamedaytmbackend.dto;

import java.util.List;
import java.util.UUID;

public record SmartPickGameRequest(
        Integer excludeLastN,
        String themeMode,
        String theme,
        Boolean themeActive,
        String category,
        String tags,
        Boolean ignoreHistory,
        List<UUID> excludeTemplateIds
) {
}
