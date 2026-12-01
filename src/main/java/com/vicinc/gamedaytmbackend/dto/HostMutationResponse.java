package com.vicinc.gamedaytmbackend.dto;

public record HostMutationResponse(
        HostUserDto user,
        ActivityLogDto activityLog
) {
}
