package com.vicinc.gamedaytmbackend.dto;

import com.vicinc.gamedaytmbackend.domain.Role;
import java.time.Instant;
import java.util.UUID;

public record HostUserDto(
        UUID id,
        String username,
        String displayName,
        Role role,
        String avatarColor,
        String badge,
        Integer score,
        Integer monopolyCash,
        String secretMission,
        String secretMissionStatus,
        String metadataJson,
        Boolean isActive,
        Instant createdAt
) {
}
