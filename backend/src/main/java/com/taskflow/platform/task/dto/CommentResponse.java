package com.taskflow.platform.task.dto;

import com.taskflow.platform.task.entity.TaskComment;
import com.taskflow.platform.user.dto.UserBrief;
import com.taskflow.platform.user.dto.UserResponse;

import java.time.LocalDateTime;

public record CommentResponse(
        Long id,
        Long taskId,
        UserBrief user,
        String content,
        LocalDateTime createdAt
) {
    public static CommentResponse from(TaskComment comment) {
        return new CommentResponse(
                comment.getId(),
                comment.getTaskId(),
                UserResponse.brief(comment.getUser()),
                comment.getContent(),
                comment.getCreatedAt()
        );
    }
}
