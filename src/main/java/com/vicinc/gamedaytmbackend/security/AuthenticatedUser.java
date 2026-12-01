package com.vicinc.gamedaytmbackend.security;

import com.vicinc.gamedaytmbackend.domain.Role;
import java.time.Instant;
import java.util.UUID;

public record AuthenticatedUser(
        UUID userId,
        String username,
        Role role,
        Instant expiresAt,
        String tokenId,
        boolean viaHostKey
) {
    public static AuthenticatedUser hostKeyPrincipal() {
        return new AuthenticatedUser(null, "host-admin-key", Role.HOST, null, null, true);
    }
}
