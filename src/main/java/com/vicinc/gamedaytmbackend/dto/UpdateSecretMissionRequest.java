package com.vicinc.gamedaytmbackend.dto;

public record UpdateSecretMissionRequest(
        String secretMission,
        String secretMissionStatus,
        Integer bonusPoints,
        String reason,
        String metadataJson
) {
}
