package com.vicinc.gamedaytmbackend.dto;

import java.util.UUID;

public record PlayerActionRequest(
        String actionType,
        String answer,
        Double value,
        Integer reactionTimeMs,
        Integer reactionMs,
        Integer number,
        Integer guess,
        Double timeSeconds,
        UUID targetUserId,
        UUID submissionId,
        String choiceKey,
        String content,
        String text,
        String metadataJson
) {
    public Integer resolvedReactionTimeMs() {
        if (reactionTimeMs != null) {
            return reactionTimeMs;
        }
        if (reactionMs != null) {
            return reactionMs;
        }
        return value != null ? (int) Math.round(value) : null;
    }

    public Integer resolvedNumber() {
        if (number != null) {
            return number;
        }
        if (guess != null) {
            return guess;
        }
        return value != null ? (int) Math.round(value) : null;
    }

    public String resolvedContent() {
        if (content != null && !content.isBlank()) {
            return content;
        }
        return (text != null && !text.isBlank()) ? text : answer;
    }

    public Double resolvedTimeSeconds() {
        return timeSeconds != null ? timeSeconds : value;
    }
}
