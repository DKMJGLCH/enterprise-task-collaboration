package com.taskflow.platform.task.dto;

import com.taskflow.platform.common.enums.TaskPriority;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class TaskUpdateRequest {

    @NotBlank(message = "请输入任务标题")
    @Size(max = 200, message = "任务标题不能超过 200 个字符")
    private String title;

    @Size(max = 10000, message = "任务描述不能超过 10000 个字符")
    private String description;

    private TaskPriority priority = TaskPriority.MEDIUM;

    private Long assigneeId;

    private LocalDateTime dueDate;

    @Min(value = 0, message = "进度不能小于 0")
    @Max(value = 100, message = "进度不能大于 100")
    private Integer progress = 0;

    @NotNull(message = "缺少任务版本号，请刷新后重试")
    private Long version;
}
