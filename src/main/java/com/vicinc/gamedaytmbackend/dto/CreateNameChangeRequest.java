package com.vicinc.gamedaytmbackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateNameChangeRequest(
        @NotBlank(message = "Requested display name is required")
        @Size(min = 1, max = 100, message = "Display name must be between 1 and 100 characters")
        String requestedDisplayName,
        String reason
) {
}
