package com.taskflow.platform.task.controller;

import com.taskflow.platform.common.ApiResponse;
import com.taskflow.platform.common.PageResult;
import com.taskflow.platform.log.aspect.LogOperation;
import com.taskflow.platform.task.dto.CommentRequest;
import com.taskflow.platform.task.dto.CommentResponse;
import com.taskflow.platform.task.dto.TaskCreateRequest;
import com.taskflow.platform.task.dto.TaskDetailResponse;
import com.taskflow.platform.task.dto.TaskQuery;
import com.taskflow.platform.task.dto.TaskResponse;
import com.taskflow.platform.task.dto.TaskTransitionRequest;
import com.taskflow.platform.task.dto.TaskUpdateRequest;
import com.taskflow.platform.task.service.TaskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    @GetMapping
    @PreAuthorize("hasAuthority('TASK_VIEW')")
    public ApiResponse<PageResult<TaskResponse>> list(TaskQuery query) {
        return ApiResponse.success(taskService.list(query));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('TASK_VIEW')")
    public ApiResponse<TaskDetailResponse> detail(@PathVariable Long id) {
        return ApiResponse.success(taskService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('TASK_CREATE')")
    @LogOperation(module = "任务管理", action = "创建任务")
    public ApiResponse<TaskResponse> create(@Valid @RequestBody TaskCreateRequest request) {
        return ApiResponse.success("任务创建成功", taskService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('TASK_UPDATE')")
    @LogOperation(module = "任务管理", action = "编辑任务")
    public ApiResponse<TaskResponse> update(@PathVariable Long id,
                                            @Valid @RequestBody TaskUpdateRequest request) {
        return ApiResponse.success("任务已更新", taskService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('TASK_DELETE')")
    @LogOperation(module = "任务管理", action = "删除任务")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        taskService.delete(id);
        return ApiResponse.success();
    }

    @PostMapping("/{id}/transition")
    @PreAuthorize("hasAuthority('TASK_TRANSITION')")
    @LogOperation(module = "任务管理", action = "流转任务状态")
    public ApiResponse<TaskResponse> transition(@PathVariable Long id,
                                                @Valid @RequestBody TaskTransitionRequest request) {
        return ApiResponse.success("任务状态已更新", taskService.transition(id, request));
    }

    @GetMapping("/{id}/comments")
    @PreAuthorize("hasAuthority('TASK_VIEW')")
    public ApiResponse<List<CommentResponse>> comments(@PathVariable Long id) {
        return ApiResponse.success(taskService.comments(id));
    }

    @PostMapping("/{id}/comments")
    @PreAuthorize("hasAuthority('COMMENT_CREATE')")
    @LogOperation(module = "任务协作", action = "发表评论")
    public ApiResponse<CommentResponse> addComment(@PathVariable Long id,
                                                   @Valid @RequestBody CommentRequest request) {
        return ApiResponse.success("评论已发布", taskService.addComment(id, request));
    }

    @DeleteMapping("/{id}/comments/{commentId}")
    @PreAuthorize("hasAuthority('COMMENT_CREATE')")
    @LogOperation(module = "任务协作", action = "删除评论")
    public ApiResponse<Void> deleteComment(@PathVariable Long id, @PathVariable Long commentId) {
        taskService.deleteComment(id, commentId);
        return ApiResponse.success();
    }
}
