package com.taskflow.platform.user.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

public record UserProfile(
        Long id,
        String username,
        String realName,
        String email,
        String avatar,
        String department,
        String jobTitle,
        LocalDateTime lastLoginAt,
        List<String> roles,
        List<String> roleNames,
        Set<String> permissions
) {
}
