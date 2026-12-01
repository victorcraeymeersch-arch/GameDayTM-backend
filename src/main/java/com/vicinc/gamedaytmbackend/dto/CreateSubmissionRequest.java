package com.vicinc.gamedaytmbackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateSubmissionRequest(
        @NotBlank(message = "Submission content is required")
        @Size(max = 5000, message = "Submission content must be at most 5000 characters")
        String content,
        String metadataJson,
        Boolean replaceExisting
) {
}
