package com.taskflow.platform.user.dto;

import com.taskflow.platform.user.entity.Role;
import com.taskflow.platform.user.entity.User;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public record UserResponse(
        Long id,
        String username,
        String realName,
        String email,
        String avatar,
        String department,
        String jobTitle,
        Integer status,
        List<RoleResponse> roles,
        LocalDateTime lastLoginAt,
        LocalDateTime createdAt
) {
    public static UserResponse from(User user) {
        List<RoleResponse> roles = user.getRoles().stream()
                .sorted(Comparator.comparing(Role::getId))
                .map(role -> new RoleResponse(role.getId(), role.getCode(), role.getName(), role.getDescription()))
                .toList();
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getRealName(),
                user.getEmail(),
                user.getAvatar(),
                user.getDepartment(),
                user.getJobTitle(),
                user.getStatus(),
                roles,
                user.getLastLoginAt(),
                user.getCreatedAt()
        );
    }

    public static UserBrief brief(User user) {
        return new UserBrief(user.getId(), user.getUsername(), user.getRealName(),
                user.getAvatar(), user.getDepartment(), user.getJobTitle());
    }

    public static UserProfile profile(User user) {
        List<Role> roleList = user.getRoles().stream()
                .sorted(Comparator.comparing(Role::getId))
                .toList();
        Set<String> permissions = roleList.stream()
                .flatMap(role -> role.permissionCodes().stream())
                .collect(Collectors.toSet());
        return new UserProfile(
                user.getId(),
                user.getUsername(),
                user.getRealName(),
                user.getEmail(),
                user.getAvatar(),
                user.getDepartment(),
                user.getJobTitle(),
                user.getLastLoginAt(),
                roleList.stream().map(Role::getCode).toList(),
                roleList.stream().map(Role::getName).toList(),
                permissions
        );
    }
}
