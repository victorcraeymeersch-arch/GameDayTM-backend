package com.vicinc.gamedaytmbackend.dto;

import java.util.List;

public record SmartPickGameResponse(
        GameTemplateDto selectedTemplate,
        boolean historyAvoided,
        boolean themeModeActive,
        List<String> excludedRecentTitles,
        List<String> excludedCategories,
        int candidateCount
) {
}
