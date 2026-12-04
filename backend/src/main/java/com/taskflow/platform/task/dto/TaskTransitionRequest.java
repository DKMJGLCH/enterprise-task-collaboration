package com.taskflow.platform.task.dto;

import com.taskflow.platform.common.enums.TaskStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TaskTransitionRequest {

    @NotNull(message = "请选择目标状态")
    private TaskStatus status;

    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String comment;
}
