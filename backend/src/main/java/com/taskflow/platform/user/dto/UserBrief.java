package com.taskflow.platform.user.dto;

public record UserBrief(
        Long id,
        String username,
        String realName,
        String avatar,
        String department,
        String jobTitle
) {
}
