package com.taskflow.platform.task.service;

import com.taskflow.platform.common.PageResult;
import com.taskflow.platform.common.enums.TaskPriority;
import com.taskflow.platform.common.enums.TaskStatus;
import com.taskflow.platform.common.exception.BusinessException;
import com.taskflow.platform.security.SecurityUtils;
import com.taskflow.platform.security.UserPrincipal;
import com.taskflow.platform.task.dto.ActivityResponse;
import com.taskflow.platform.task.dto.CommentRequest;
import com.taskflow.platform.task.dto.CommentResponse;
import com.taskflow.platform.task.dto.TaskCreateRequest;
import com.taskflow.platform.task.dto.TaskDetailResponse;
import com.taskflow.platform.task.dto.TaskQuery;
import com.taskflow.platform.task.dto.TaskResponse;
import com.taskflow.platform.task.dto.TaskTransitionRequest;
import com.taskflow.platform.task.dto.TaskUpdateRequest;
import com.taskflow.platform.task.entity.Task;
import com.taskflow.platform.task.entity.TaskActivity;
import com.taskflow.platform.task.entity.TaskComment;
import com.taskflow.platform.task.repository.TaskActivityRepository;
import com.taskflow.platform.task.repository.TaskCommentRepository;
import com.taskflow.platform.task.repository.TaskRepository;
import com.taskflow.platform.user.entity.User;
import com.taskflow.platform.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TaskService {

    private static final DateTimeFormatter TASK_NO_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final TaskRepository taskRepository;
    private final TaskCommentRepository commentRepository;
    private final TaskActivityRepository activityRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public PageResult<TaskResponse> list(TaskQuery query) {
        UserPrincipal principal = SecurityUtils.requireUser();
        Specification<Task> specification = buildSpecification(query, principal);
        PageRequest pageable = PageRequest.of(query.safePage() - 1, query.safeSize(),
                Sort.by(Sort.Direction.DESC, "updatedAt"));
        Page<Task> page = taskRepository.findAll(specification, pageable);
        return PageResult.of(page.map(TaskResponse::from));
    }

    @Transactional(readOnly = true)
    public TaskDetailResponse detail(Long id) {
        Task task = requireAccessibleEntity(id);
        List<TaskComment> comments = commentRepository.findByTaskIdOrderByCreatedAtAsc(task.getId());
        List<ActivityResponse> activities = activityRepository
                .findByTaskIdOrderByCreatedAtAsc(task.getId()).stream()
                .map(ActivityResponse::from)
                .toList();
        TaskResponse response = TaskResponse.from(task, comments.size());
        return new TaskDetailResponse(response,
                comments.stream().map(CommentResponse::from).toList(),
                activities);
    }

    @Transactional
    public TaskResponse create(TaskCreateRequest request) {
        UserPrincipal principal = SecurityUtils.requireUser();
        User creator = requireUser(principal.getId());
        User assignee = creator;
        if (request.getAssigneeId() != null) {
            assignee = resolveAssignee(request.getAssigneeId(), principal);
        }
        Task task = Task.builder()
                .taskNo(nextTaskNo())
                .title(request.getTitle().trim())
                .description(trimToNull(request.getDescription()))
                .status(TaskStatus.TODO)
                .priority(request.getPriority() == null ? TaskPriority.MEDIUM : request.getPriority())
                .progress(normalizeProgress(request.getProgress()))
                .assignee(assignee)
                .creator(creator)
                .dueDate(request.getDueDate())
                .deleted(false)
                .build();
        taskRepository.save(task);
        recordActivity(task.getId(), creator, "CREATED", null, TaskStatus.TODO.name(), null);
        return TaskResponse.from(task);
    }

    @Transactional
    public TaskResponse update(Long id, TaskUpdateRequest request) {
        UserPrincipal principal = SecurityUtils.requireUser();
        Task task = requireAccessibleEntity(id);
        if (!canEdit(task, principal)) {
            throw BusinessException.forbidden("只有任务创建人或管理者可以编辑任务");
        }
        if (!Objects.equals(task.getVersion(), request.getVersion())) {
            throw BusinessException.conflict("任务已被其他人更新，请刷新后重试");
        }

        if (principal.hasPermission("TASK_ASSIGN")) {
            task.setAssignee(request.getAssigneeId() == null ? null : resolveAssignee(request.getAssigneeId(), principal));
        } else if (request.getAssigneeId() != null) {
            if (!request.getAssigneeId().equals(principal.getId())) {
                throw BusinessException.forbidden("你没有分配任务的权限");
            }
            task.setAssignee(requireUser(principal.getId()));
        }

        task.setTitle(request.getTitle().trim());
        task.setDescription(trimToNull(request.getDescription()));
        task.setPriority(request.getPriority() == null ? TaskPriority.MEDIUM : request.getPriority());
        task.setDueDate(request.getDueDate());
        task.setProgress(normalizeProgress(request.getProgress()));
        User operator = requireUser(principal.getId());
        recordActivity(task.getId(), operator, "UPDATED", task.getStatus().name(), task.getStatus().name(), null);
        taskRepository.saveAndFlush(task);
        return TaskResponse.from(task);
    }

    @Transactional
    public void delete(Long id) {
        UserPrincipal principal = SecurityUtils.requireUser();
        Task task = requireAccessibleEntity(id);
        if (!canEdit(task, principal)) {
            throw BusinessException.forbidden("只有任务创建人或管理者可以删除任务");
        }
        recordActivity(task.getId(), requireUser(principal.getId()), "DELETED",
                task.getStatus().name(), task.getStatus().name(), null);
        task.setDeleted(true);
        taskRepository.save(task);
    }

    @Transactional
    public TaskResponse transition(Long id, TaskTransitionRequest request) {
        UserPrincipal principal = SecurityUtils.requireUser();
        Task task = requireAccessibleEntity(id);
        if (!canTransition(task, principal)) {
            throw BusinessException.forbidden("只有任务创建人、负责人或管理者可以推进任务状态");
        }
        TaskStatus target = request.getStatus();
        TaskStatus current = task.getStatus();
        if (current == target) {
            throw BusinessException.badRequest("任务已经处于该状态");
        }
        if (!current.canTransitionTo(target)) {
            throw BusinessException.badRequest("不允许从「" + current.getLabel() + "」流转到「" + target.getLabel() + "」");
        }

        task.setStatus(target);
        if (target == TaskStatus.DONE) {
            task.setCompletedAt(LocalDateTime.now());
            task.setProgress(100);
        } else {
            task.setCompletedAt(null);
            if (current == TaskStatus.DONE && task.getProgress() != null && task.getProgress() >= 100) {
                task.setProgress(90);
            }
        }
        String detail = StringUtils.hasText(request.getComment()) ? request.getComment().trim() : null;
        recordActivity(task.getId(), requireUser(principal.getId()), "STATUS_CHANGED",
                current.name(), target.name(), detail);
        taskRepository.saveAndFlush(task);
        return TaskResponse.from(task,
                commentRepository.countByTaskId(task.getId()));
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> comments(Long taskId) {
        Task task = requireAccessibleEntity(taskId);
        return commentRepository.findByTaskIdOrderByCreatedAtAsc(task.getId()).stream()
                .map(CommentResponse::from)
                .toList();
    }

    @Transactional
    public CommentResponse addComment(Long taskId, CommentRequest request) {
        UserPrincipal principal = SecurityUtils.requireUser();
        Task task = requireAccessibleEntity(taskId);
        if (!canAccess(task, principal)) {
            throw BusinessException.forbidden("你没有权限评论该任务");
        }
        User user = requireUser(principal.getId());
        TaskComment comment = TaskComment.builder()
                .taskId(task.getId())
                .user(user)
                .content(request.getContent().trim())
                .build();
        commentRepository.save(comment);
        String excerpt = comment.getContent().length() > 120
                ? comment.getContent().substring(0, 120) + "…" : comment.getContent();
        recordActivity(task.getId(), user, "COMMENTED", null, null, excerpt);
        return CommentResponse.from(comment);
    }

    @Transactional
    public void deleteComment(Long taskId, Long commentId) {
        UserPrincipal principal = SecurityUtils.requireUser();
        Task task = requireAccessibleEntity(taskId);
        TaskComment comment = commentRepository.findByIdAndTaskId(commentId, task.getId())
                .orElseThrow(() -> BusinessException.notFound("评论不存在"));
        if (!comment.getUser().getId().equals(principal.getId()) && !principal.isAdminOrManager()) {
            throw BusinessException.forbidden("只能删除自己的评论");
        }
        commentRepository.delete(comment);
    }

    /**
     * 供文件模块等跨模块协作使用，统一做任务存在性与数据范围校验。
     */
    @Transactional(readOnly = true)
    public Task requireAccessibleEntity(Long id) {
        UserPrincipal principal = SecurityUtils.requireUser();
        Task task = taskRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> BusinessException.notFound("任务不存在或已删除"));
        if (!canAccess(task, principal)) {
            throw BusinessException.forbidden("你没有权限访问该任务");
        }
        return task;
    }

    @Transactional(readOnly = true)
    public boolean canAccess(Task task, UserPrincipal principal) {
        if (principal.isAdminOrManager()) {
            return true;
        }
        return principal.getId().equals(task.getCreator().getId())
                || (task.getAssignee() != null && principal.getId().equals(task.getAssignee().getId()));
    }

    private boolean canEdit(Task task, UserPrincipal principal) {
        return principal.isAdminOrManager() || principal.getId().equals(task.getCreator().getId());
    }

    private boolean canTransition(Task task, UserPrincipal principal) {
        return principal.isAdminOrManager()
                || principal.getId().equals(task.getCreator().getId())
                || (task.getAssignee() != null && principal.getId().equals(task.getAssignee().getId()));
    }

    private User resolveAssignee(Long assigneeId, UserPrincipal principal) {
        if (!assigneeId.equals(principal.getId()) && !principal.hasPermission("TASK_ASSIGN")) {
            throw BusinessException.forbidden("你没有将任务分配给其他成员的权限");
        }
        User assignee = requireUser(assigneeId);
        if (!assignee.isEnabled()) {
            throw BusinessException.badRequest("不能将任务分配给已停用的成员");
        }
        return assignee;
    }

    private User requireUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("成员不存在"));
    }

    private void recordActivity(Long taskId, User operator, String action,
                                String fromStatus, String toStatus, String detail) {
        TaskActivity activity = TaskActivity.builder()
                .taskId(taskId)
                .operator(operator)
                .action(action)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .detail(detail == null ? null : detail.substring(0, Math.min(detail.length(), 500)))
                .build();
        activityRepository.save(activity);
    }

    private Specification<Task> buildSpecification(TaskQuery query, UserPrincipal principal) {
        TaskStatus status = parseEnum(TaskStatus.class, query.getStatus(), "任务状态");
        TaskPriority priority = parseEnum(TaskPriority.class, query.getPriority(), "优先级");
        LocalDateTime dueFrom = query.getDueDateFrom() == null ? null : query.getDueDateFrom().atStartOfDay();
        LocalDateTime dueTo = query.getDueDateTo() == null ? null : query.getDueDateTo().plusDays(1).atStartOfDay();
        LocalDateTime now = LocalDateTime.now();

        return (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isFalse(root.get("deleted")));
            if (!principal.isAdminOrManager()) {
                predicates.add(cb.or(
                        cb.equal(root.get("creator").get("id"), principal.getId()),
                        cb.equal(root.get("assignee").get("id"), principal.getId())
                ));
            }
            if (StringUtils.hasText(query.getKeyword())) {
                String pattern = "%" + query.getKeyword().trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), pattern),
                        cb.like(cb.lower(root.get("taskNo")), pattern)
                ));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }
            if (query.getAssigneeId() != null) {
                predicates.add(cb.equal(root.get("assignee").get("id"), query.getAssigneeId()));
            }
            if (query.getCreatorId() != null) {
                predicates.add(cb.equal(root.get("creator").get("id"), query.getCreatorId()));
            }
            if (dueFrom != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("dueDate"), dueFrom));
            }
            if (dueTo != null) {
                predicates.add(cb.lessThan(root.get("dueDate"), dueTo));
            }
            if (Boolean.TRUE.equals(query.getOverdue())) {
                predicates.add(cb.lessThan(root.get("dueDate"), now));
                predicates.add(root.get("status").in(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.IN_REVIEW));
            }
            if ("assigned".equalsIgnoreCase(query.getView())) {
                predicates.add(cb.equal(root.get("assignee").get("id"), principal.getId()));
            } else if ("created".equalsIgnoreCase(query.getView())) {
                predicates.add(cb.equal(root.get("creator").get("id"), principal.getId()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private <E extends Enum<E>> E parseEnum(Class<E> enumClass, String raw, String fieldLabel) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        try {
            return Enum.valueOf(enumClass, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw BusinessException.badRequest(fieldLabel + "参数不正确");
        }
    }

    private String nextTaskNo() {
        String random = UUID.randomUUID().toString().replace("-", "")
                .substring(0, 6).toUpperCase(Locale.ROOT);
        return "TF-" + LocalDate.now().format(TASK_NO_DATE) + "-" + random;
    }

    private Integer normalizeProgress(Integer progress) {
        if (progress == null) {
            return 0;
        }
        return Math.max(0, Math.min(100, progress));
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
