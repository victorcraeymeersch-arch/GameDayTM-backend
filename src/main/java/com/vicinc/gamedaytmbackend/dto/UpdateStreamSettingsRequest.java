package com.vicinc.gamedaytmbackend.dto;

import java.util.UUID;

public record UpdateStreamSettingsRequest(
        String mode,
        String streamTitle,
        String streamDescription,
        String youtubeUrl,
        String twitchUrl,
        UUID activeReplayId,
        Integer viewerBoost
) {
}
