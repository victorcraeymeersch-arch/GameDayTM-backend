package com.vicinc.gamedaytmbackend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record InvitePlayerRequest(
        @NotBlank(message = "Username is required")
        @Size(min = 2, max = 64, message = "Username must be between 2 and 64 characters")
        @Pattern(regexp = "^[a-zA-Z0-9_.-]+$", message = "Username may only contain letters, numbers, underscores, dots, and hyphens")
        String username,

        @NotBlank(message = "Display name is required")
        @Size(max = 100, message = "Display name must be at most 100 characters")
        String displayName,

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        @Size(max = 160)
        String email,

        String avatarColor,
        String badge,
        String secretMission,
        Boolean allowNameChange,
        Integer score,
        Integer initialScore,
        Integer startingPoints,
        Integer points,
        Integer monopolyCash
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
