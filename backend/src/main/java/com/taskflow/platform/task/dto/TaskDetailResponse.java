package com.taskflow.platform.task.dto;

import java.util.List;

public record TaskDetailResponse(
        TaskResponse task,
        List<CommentResponse> comments,
        List<ActivityResponse> activities
) {
}
