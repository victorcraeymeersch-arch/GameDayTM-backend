package com.vicinc.gamedaytmbackend.dto;

import com.vicinc.gamedaytmbackend.domain.Role;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record HostUserDto(
        UUID id,
        String username,
        String displayName,
        Role role,
        String avatarColor,
        String badge,
        Integer score,
        Integer totalScore,
        Integer points,
        Integer monopolyCash,
        String secretMission,
        String secretMissionStatus,
        String metadataJson,
        Boolean isActive,
        Instant createdAt,
        Integer playerNumber,
        String email,
        Integer age,
        String bio,
        Map<String, String> socialLinks,
        Object gamePreferences,
        Boolean allowNameChange,
        Boolean secretMissionHidden,
        Boolean pendingActivation,
        Boolean acceptedTerms,
        Instant activatedAt,
        String emailStatus,
        String emailMessage,
        String activationUrl
) {
}
