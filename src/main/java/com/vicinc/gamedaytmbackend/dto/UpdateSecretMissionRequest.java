package com.vicinc.gamedaytmbackend.dto;

import com.vicinc.gamedaytmbackend.domain.SecretMissionStatus;

public record UpdateSecretMissionRequest(
        String secretMission,
        SecretMissionStatus secretMissionStatus,
        Integer bonusPoints,
        String reason
) {
}
