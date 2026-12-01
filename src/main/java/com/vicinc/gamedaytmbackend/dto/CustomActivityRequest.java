package com.vicinc.gamedaytmbackend.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.UUID;

public record CustomActivityRequest(
        UUID targetUserId,
        String actionType,
        @NotBlank(message = "title is required")
        String title,
        String detail,
        Integer pointsDelta,
        Integer monopolyDelta,
        String metadataJson
) {
}
