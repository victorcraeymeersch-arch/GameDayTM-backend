package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;

public record ActivationTokenInfoResponse(
        boolean valid,
        boolean expired,
        String username,
        String displayName,
        String email,
        Integer playerNumber,
        Integer score,
        Instant expiresAt,
        String message
) {
}
