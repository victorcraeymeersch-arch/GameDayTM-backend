package com.vicinc.gamedaytmbackend.dto;

import com.vicinc.gamedaytmbackend.domain.Role;
import java.util.Map;
import java.util.UUID;

public record UserProfileDto(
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
        Integer playerNumber,
        String email,
        Integer age,
        String bio,
        Map<String, String> socialLinks,
        Object gamePreferences,
        Object gameExperience,
        Boolean allowNameChange,
        Boolean secretMissionHidden,
        Boolean acceptedTerms
) {
}
