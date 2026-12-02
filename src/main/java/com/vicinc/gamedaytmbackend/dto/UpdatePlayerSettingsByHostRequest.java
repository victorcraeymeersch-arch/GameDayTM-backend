package com.vicinc.gamedaytmbackend.dto;

public record UpdatePlayerSettingsByHostRequest(
        Boolean allowNameChange,
        Boolean isActive,
        Boolean secretMissionHidden,
        String email,
        String avatarColor,
        String badge,
        String displayName
) {
}
