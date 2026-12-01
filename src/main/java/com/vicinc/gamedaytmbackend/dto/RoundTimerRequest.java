package com.vicinc.gamedaytmbackend.dto;

public record RoundTimerRequest(
        Integer durationSeconds,
        Boolean clearTimer
) {
}
