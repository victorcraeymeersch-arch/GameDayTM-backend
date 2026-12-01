package com.vicinc.gamedaytmbackend.dto;

import java.util.UUID;

public record VoteOptionSummaryDto(
        String key,
        String label,
        UUID targetUserId,
        UUID submissionId,
        long votes,
        double percentage
) {
}
