package com.vicinc.gamedaytmbackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AdjustMonopolyRequest(
        @NotNull(message = "userId is required")
        UUID userId,
        @NotNull(message = "delta is required")
        Integer delta,
        @NotBlank(message = "reason is required")
        String reason,
        Boolean allowNegative,
        String metadataJson
) {
}
