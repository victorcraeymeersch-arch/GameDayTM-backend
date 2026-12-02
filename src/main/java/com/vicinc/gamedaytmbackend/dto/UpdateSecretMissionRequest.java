package com.vicinc.gamedaytmbackend.dto;

public record UpdateSecretMissionRequest(
        String secretMission,
        String secretMissionStatus,
        String status,
        Integer bonusPoints,
        Integer pointsDelta,
        Integer points,
        String reason,
        String metadataJson
) {
    public String resolvedStatus() {
        if (secretMissionStatus != null && !secretMissionStatus.isBlank()) {
            return secretMissionStatus.trim();
        }
        if (status != null && !status.isBlank()) {
            return status.trim();
        }
        return null;
    }

    public Integer resolvedBonusPoints() {
        if (bonusPoints != null) {
            return bonusPoints;
        }
        if (pointsDelta != null) {
            return pointsDelta;
        }
        return points;
    }
}
