package com.vicinc.gamedaytmbackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ActivateAccountRequest(
        @NotBlank(message = "Activation token is required")
        String token,

        @NotBlank(message = "Display name is required")
        @Size(max = 100, message = "Display name must be at most 100 characters")
        String displayName,

        @NotBlank(message = "Password is required")
        @Size(min = 3, max = 128, message = "Password must be between 3 and 128 characters")
        String password,

        Boolean acceptedTerms,
        String username,
        Integer age,
        String bio,
        Integer score,
        Integer initialScore,
        Integer startingPoints,
        Integer points
) {
    public Integer resolvedStartingScore() {
        if (score != null) {
            return score;
        }
        if (initialScore != null) {
            return initialScore;
        }
        if (startingPoints != null) {
            return startingPoints;
        }
        return points;
    }
}
