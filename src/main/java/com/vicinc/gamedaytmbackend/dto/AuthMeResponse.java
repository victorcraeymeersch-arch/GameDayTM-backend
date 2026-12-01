package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;

public record AuthMeResponse(
        Instant expiresAt,
        UserProfileDto user
) {
}
