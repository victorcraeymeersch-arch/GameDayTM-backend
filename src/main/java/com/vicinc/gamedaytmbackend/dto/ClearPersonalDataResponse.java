package com.vicinc.gamedaytmbackend.dto;

public record ClearPersonalDataResponse(
        String message,
        SettingsProfileResponse profile
) {
}
