package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;
import java.util.Map;

public record SettingsProfileResponse(
        UserProfileDto user,
        String email,
        Integer age,
        String bio,
        Map<String, String> socialLinks,
        Object gamePreferences,
        Object gameExperience,
        Boolean allowNameChange,
        Boolean secretMissionHidden,
        Boolean acceptedTerms,
        Instant acceptedTermsAt,
        NameChangeRequestDto pendingNameChangeRequest,
        String message
) {
}
