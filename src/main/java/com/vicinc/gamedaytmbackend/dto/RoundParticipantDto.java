package com.vicinc.gamedaytmbackend.dto;

import java.util.UUID;

public record RoundParticipantDto(
        UUID userId,
        String username,
        String displayName,
        String avatarColor,
        String badge,
        boolean hasSubmitted,
        boolean hasVoted,
        boolean hasParticipated,
        Integer roundPoints,
        Integer suggestedPoints,
        String metricLabel,
        String status
) {
}
