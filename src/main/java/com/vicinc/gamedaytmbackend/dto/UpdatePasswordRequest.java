package com.vicinc.gamedaytmbackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdatePasswordRequest(
        @NotBlank(message = "Password is required")
        @Size(min = 3, max = 128, message = "Password must be at least 3 characters")
        String password
) {
}
