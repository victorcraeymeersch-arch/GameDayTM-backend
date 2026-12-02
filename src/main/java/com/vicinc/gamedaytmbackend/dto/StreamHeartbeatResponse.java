package com.vicinc.gamedaytmbackend.dto;

import java.time.Instant;

public record StreamHeartbeatResponse(
        String viewerSessionId,
        long activeViewerCount,
        int viewerBoost,
        long displayViewerCount,
        Instant serverTime
) {
}
