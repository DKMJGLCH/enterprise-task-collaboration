package com.taskflow.platform.user.dto;

import java.time.Instant;

public record LoginResponse(
        String token,
        String tokenType,
        long expiresIn,
        Instant expiresAt,
        UserProfile user
) {
}
