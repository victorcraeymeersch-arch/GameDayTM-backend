package com.vicinc.gamedaytmbackend.dto;

import com.vicinc.gamedaytmbackend.domain.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank(message = "Username is required")
        @Size(min = 2, max = 64, message = "Username must be between 2 and 64 characters")
        @Pattern(regexp = "^[a-zA-Z0-9_.-]+$", message = "Username may only contain letters, numbers, underscores, dots, and hyphens")
        String username,

        @NotBlank(message = "Display name is required")
        @Size(max = 100, message = "Display name must be at most 100 characters")
        String displayName,

        @Size(max = 128, message = "Password must be at most 128 characters")
        String password,

        Role role,
        String avatarColor,
        String badge,
        Integer score,
        Integer initialScore,
        Integer startingPoints,
        Integer points,
        Integer monopolyCash,
        String secretMission,
        String secretMissionStatus,
        String metadataJson,
        String email,
        Boolean allowNameChange,
        Integer age,
        String bio,
        Boolean sendInvite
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
