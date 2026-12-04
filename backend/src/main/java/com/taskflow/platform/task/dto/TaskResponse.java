package com.taskflow.platform.task.dto;

import com.taskflow.platform.task.entity.Task;
import com.taskflow.platform.user.dto.UserBrief;
import com.taskflow.platform.user.dto.UserResponse;

import java.time.LocalDateTime;

public record TaskResponse(
        Long id,
        String taskNo,
        String title,
        String description,
        String status,
        String statusLabel,
        String priority,
        String priorityLabel,
        Integer progress,
        UserBrief assignee,
        UserBrief creator,
        LocalDateTime dueDate,
        LocalDateTime completedAt,
        boolean overdue,
        Long version,
        long commentCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static TaskResponse from(Task task) {
        return from(task, 0);
    }

    public static TaskResponse from(Task task, long commentCount) {
        return new TaskResponse(
                task.getId(),
                task.getTaskNo(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus().name(),
                task.getStatus().getLabel(),
                task.getPriority().name(),
                task.getPriority().getLabel(),
                task.getProgress(),
                task.getAssignee() == null ? null : UserResponse.brief(task.getAssignee()),
                UserResponse.brief(task.getCreator()),
                task.getDueDate(),
                task.getCompletedAt(),
                task.isOverdue(),
                task.getVersion(),
                commentCount,
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }
}
