package com.vicinc.gamedaytmbackend.dto;

import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.SecretMissionStatus;
import java.util.UUID;

public record UserProfileDto(
        UUID id,
        String username,
        String displayName,
        Role role,
        String avatarColor,
        String badge,
        Integer score,
        Integer monopolyCash,
        String secretMission,
        SecretMissionStatus secretMissionStatus
) {
}
