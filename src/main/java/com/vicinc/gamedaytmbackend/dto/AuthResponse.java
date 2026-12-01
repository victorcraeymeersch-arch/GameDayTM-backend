package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;

public record AuthResponse(
        String token,
        Instant expiresAt,
        UserProfileDto user
) {
}
