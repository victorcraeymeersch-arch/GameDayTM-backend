package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;

public record InvitePlayerResponse(
        HostUserDto user,
        String activationToken,
        String activationUrl,
        Instant expiresAt,
        boolean emailSent,
        String emailStatus,
        String emailStatusMessage,
        String emailMessage
) {
}
