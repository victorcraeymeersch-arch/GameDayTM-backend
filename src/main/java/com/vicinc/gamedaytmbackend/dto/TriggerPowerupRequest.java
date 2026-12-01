package com.vicinc.gamedaytmbackend.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.UUID;

public record TriggerPowerupRequest(
        UUID targetUserId,
        Boolean isSabotage,
        String actionType,
        @NotBlank(message = "powerupName is required")
        String powerupName,
        String description,
        Integer pointsDelta,
        Integer monopolyDelta,
        Boolean allowNegativeMonopoly,
        String metadataJson
) {
}
