package com.vicinc.gamedaytmbackend.dto;

import java.util.Map;

public record UpdateSettingsProfileRequest(
        String username,
        String displayName,
        String email,
        Integer age,
        String bio,
        Map<String, String> socialLinks,
        Object gamePreferences,
        Object gameExperience,
        String avatarColor,
        String badge,
        Boolean secretMissionHidden,
        String nameChangeReason
) {
}
