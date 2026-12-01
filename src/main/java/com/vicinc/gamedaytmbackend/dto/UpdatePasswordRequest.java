package com.vicinc.gamedaytmbackend.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

public record UpdatePasswordRequest(
        @Size(min = 3, max = 128, message = "Password must be at least 3 characters")
        String password,
        @Size(min = 3, max = 128, message = "New password must be at least 3 characters")
        String newPassword
) {
    @AssertTrue(message = "Password (password or newPassword) is required")
    public boolean isPasswordProvided() {
        String resolved = resolvedPassword();
        return resolved != null && !resolved.isBlank();
    }

    public String resolvedPassword() {
        if (newPassword != null && !newPassword.isBlank()) {
            return newPassword;
        }
        return password;
    }
}
