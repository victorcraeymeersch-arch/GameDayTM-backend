package com.vicinc.gamedaytmbackend.dto;

public record ScoreSubmissionResponse(
        RoundSubmissionDto submission,
        HostUserDto user,
        ActivityLogDto activityLog
) {
}
