package com.taskflow.platform.user.dto;

public record RoleResponse(
        Long id,
        String code,
        String name,
        String description
) {
}
