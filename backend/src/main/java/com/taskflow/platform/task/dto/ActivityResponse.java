package com.taskflow.platform.task.dto;

import com.taskflow.platform.common.enums.TaskStatus;
import com.taskflow.platform.task.entity.TaskActivity;
import com.taskflow.platform.user.dto.UserBrief;
import com.taskflow.platform.user.dto.UserResponse;

import java.time.LocalDateTime;

public record ActivityResponse(
        Long id,
        UserBrief operator,
        String action,
        String actionLabel,
        String fromStatus,
        String fromStatusLabel,
        String toStatus,
        String toStatusLabel,
        String detail,
        LocalDateTime createdAt
) {
    public static ActivityResponse from(TaskActivity activity) {
        return new ActivityResponse(
                activity.getId(),
                UserResponse.brief(activity.getOperator()),
                activity.getAction(),
                actionLabel(activity.getAction()),
                activity.getFromStatus(),
                statusLabel(activity.getFromStatus()),
                activity.getToStatus(),
                statusLabel(activity.getToStatus()),
                activity.getDetail(),
                activity.getCreatedAt()
        );
    }

    private static String statusLabel(String status) {
        if (status == null) {
            return null;
        }
        try {
            return TaskStatus.valueOf(status).getLabel();
        } catch (IllegalArgumentException ex) {
            return status;
        }
    }

    private static String actionLabel(String action) {
        return switch (action) {
            case "CREATED" -> "创建了任务";
            case "UPDATED" -> "更新了任务信息";
            case "STATUS_CHANGED" -> "变更了任务状态";
            case "COMMENTED" -> "发表了评论";
            case "FILE_UPLOADED" -> "上传了附件";
            case "DELETED" -> "删除了任务";
            default -> action;
        };
    }
}
