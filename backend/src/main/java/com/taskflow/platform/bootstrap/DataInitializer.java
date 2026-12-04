package com.taskflow.platform.bootstrap;

import com.taskflow.platform.common.enums.TaskPriority;
import com.taskflow.platform.common.enums.TaskStatus;
import com.taskflow.platform.config.AppProperties;
import com.taskflow.platform.file.entity.StoredFile;
import com.taskflow.platform.file.repository.StoredFileRepository;
import com.taskflow.platform.file.storage.StorageService;
import com.taskflow.platform.log.entity.OperationLog;
import com.taskflow.platform.log.repository.OperationLogRepository;
import com.taskflow.platform.task.entity.Task;
import com.taskflow.platform.task.entity.TaskActivity;
import com.taskflow.platform.task.entity.TaskComment;
import com.taskflow.platform.task.repository.TaskActivityRepository;
import com.taskflow.platform.task.repository.TaskCommentRepository;
import com.taskflow.platform.task.repository.TaskRepository;
import com.taskflow.platform.user.entity.Role;
import com.taskflow.platform.user.entity.User;
import com.taskflow.platform.user.repository.RoleRepository;
import com.taskflow.platform.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 初始化管理员账号与可选演示数据。
 * 演示账号仅在 APP_DEMO_DATA_ENABLED=true 时创建，生产环境应关闭。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.bootstrap", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DataInitializer implements CommandLineRunner {

    private final AppProperties appProperties;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final TaskRepository taskRepository;
    private final TaskActivityRepository activityRepository;
    private final TaskCommentRepository commentRepository;
    private final OperationLogRepository operationLogRepository;
    private final StoredFileRepository storedFileRepository;
    private final StorageService storageService;

    @Override
    @Transactional
    public void run(String... args) {
        Map<String, Role> roles = new HashMap<>();
        roleRepository.findAll().forEach(role -> roles.put(role.getCode(), role));
        if (!roles.containsKey("ADMIN") || !roles.containsKey("MANAGER") || !roles.containsKey("MEMBER")) {
            throw new IllegalStateException("RBAC 基础角色缺失，请检查 Flyway 迁移是否执行成功");
        }

        User admin = ensureUser("admin", appProperties.getBootstrap().getAdminPassword(),
                "顾清和", "admin@taskflow.local", "平台运营部", "系统管理员",
                Set.of(roles.get("ADMIN")));
        log.info("Bootstrap admin ready (id={})", admin.getId());

        if (!appProperties.getBootstrap().isDemoData()) {
            return;
        }

        String demoPassword = appProperties.getBootstrap().getDemoPassword();
        User manager = ensureUser("manager", demoPassword, "张伟", "zhangwei@taskflow.local",
                "项目管理部", "项目总监", Set.of(roles.get("MANAGER")));
        User lina = ensureUser("lina", demoPassword, "李娜", "lina@taskflow.local",
                "设计部", "高级视觉设计师", Set.of(roles.get("MEMBER")));
        User wangqiang = ensureUser("wangqiang", demoPassword, "王强", "wangqiang@taskflow.local",
                "研发部", "后端工程师", Set.of(roles.get("MEMBER")));
        User chenxi = ensureUser("chenxi", demoPassword, "陈曦", "chenxi@taskflow.local",
                "市场部", "市场经理", Set.of(roles.get("MEMBER")));

        if (taskRepository.countByDeletedFalse() == 0) {
            seedDemoTasks(admin, manager, lina, wangqiang, chenxi);
            seedDemoLogs(admin, manager, lina, wangqiang);
            log.info("Demo collaboration data created for TaskFlow");
        }
    }

    private User ensureUser(String username, String rawPassword, String realName, String email,
                            String department, String jobTitle, Set<Role> roles) {
        return userRepository.findWithRolesByUsername(username).orElseGet(() -> {
            User user = User.builder()
                    .username(username)
                    .password(passwordEncoder.encode(rawPassword))
                    .realName(realName)
                    .email(email)
                    .department(department)
                    .jobTitle(jobTitle)
                    .status(1)
                    .roles(new HashSet<>(roles))
                    .build();
            User saved = userRepository.save(user);
            log.info("Created bootstrap user: {} ({})", username, realName);
            return saved;
        });
    }

    private void seedDemoTasks(User admin, User manager, User lina, User wangqiang, User chenxi) {
        LocalDateTime now = LocalDateTime.now();
        AtomicInteger sequence = new AtomicInteger(1);
        List<DemoTask> demos = List.of(
                new DemoTask("Q4 品牌发布会视觉方案", "完成主视觉、邀请函与现场物料设计，12 月 15 日前输出最终定稿。",
                        TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 65, lina, manager, now.plusDays(4), null, now.minusDays(9)),
                new DemoTask("客户数据看板 2.0 指标梳理", "与业务方确认留存、转化、活跃三类指标口径，输出指标字典与看板原型。",
                        TaskStatus.IN_REVIEW, TaskPriority.URGENT, 90, wangqiang, manager, now.plusDays(1), null, now.minusDays(7)),
                new DemoTask("官网新版交互走查", "逐页走查新版官网，记录交互与视觉问题并同步至设计群。",
                        TaskStatus.TODO, TaskPriority.MEDIUM, 0, lina, lina, now.plusDays(6), null, now.minusDays(2)),
                new DemoTask("支付模块接口联调", "完成微信与支付宝回调联调，覆盖超时、重复支付和退款异常场景。",
                        TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 55, wangqiang, manager, now.minusDays(1), null, now.minusDays(12)),
                new DemoTask("渠道伙伴招募物料", "整理合作伙伴招募手册与一页纸介绍，已通过市场部内部审核。",
                        TaskStatus.DONE, TaskPriority.MEDIUM, 100, chenxi, chenxi, now.minusDays(2), now.minusDays(2), now.minusDays(10)),
                new DemoTask("移动端性能专项优化", "聚焦首屏加载、图片懒加载和列表滚动性能，目标首屏时间降低 30%。",
                        TaskStatus.TODO, TaskPriority.HIGH, 0, wangqiang, manager, now.plusDays(8), null, now.minusDays(1)),
                new DemoTask("用户访谈纪要归档", "将 8 位企业客户的访谈纪要整理成结构化文档，并提炼关键洞察。",
                        TaskStatus.DONE, TaskPriority.LOW, 100, lina, lina, now.minusDays(4), now.minusDays(4), now.minusDays(8)),
                new DemoTask("双十一活动复盘", "汇总曝光、点击、成交数据，形成活动复盘报告与下一阶段优化建议。",
                        TaskStatus.IN_REVIEW, TaskPriority.MEDIUM, 85, chenxi, chenxi, now.plusDays(2), null, now.minusDays(5)),
                new DemoTask("权限模型评审", "评审 RBAC 数据范围方案，重点确认管理者与成员的任务可见范围。",
                        TaskStatus.TODO, TaskPriority.HIGH, 0, admin, manager, now.plusDays(3), null, now.minusDays(4)),
                new DemoTask("设计组件库文档补齐", "补齐表单、弹窗、数据表格三类组件的使用说明和交互示例。",
                        TaskStatus.IN_PROGRESS, TaskPriority.LOW, 30, lina, lina, now.plusDays(9), null, now.minusDays(6)),
                new DemoTask("旧版 API 下线公告", "原计划下线 v1 接口，因仍有存量客户调用，暂缓执行。",
                        TaskStatus.CANCELLED, TaskPriority.LOW, 20, chenxi, admin, now.minusDays(3), null, now.minusDays(11)),
                new DemoTask("季度 OKR 对齐会", "完成第四季度 OKR 对齐，明确各团队关键结果与协作依赖。",
                        TaskStatus.DONE, TaskPriority.HIGH, 100, manager, manager, now.minusDays(1), now.minusDays(1), now.minusDays(13))
        );

        for (DemoTask demo : demos) {
            Task task = Task.builder()
                    .taskNo("TF-DEMO-" + String.format("%03d", sequence.getAndIncrement()))
                    .title(demo.title)
                    .description(demo.description)
                    .status(demo.status)
                    .priority(demo.priority)
                    .progress(demo.progress)
                    .assignee(demo.assignee)
                    .creator(demo.creator)
                    .dueDate(demo.dueDate)
                    .completedAt(demo.completedAt)
                    .deleted(false)
                    .build();
            task.setCreatedAt(demo.createdAt);
            task.setUpdatedAt(demo.createdAt.plusHours(5));
            taskRepository.save(task);

            TaskActivity created = TaskActivity.builder()
                    .taskId(task.getId())
                    .operator(demo.creator)
                    .action("CREATED")
                    .toStatus(TaskStatus.TODO.name())
                    .detail("发起了这项协作")
                    .createdAt(demo.createdAt.plusMinutes(3))
                    .build();
            activityRepository.save(created);

            if (demo.status != TaskStatus.TODO) {
                activityRepository.save(TaskActivity.builder()
                        .taskId(task.getId())
                        .operator(demo.assignee)
                        .action("STATUS_CHANGED")
                        .fromStatus(TaskStatus.TODO.name())
                        .toStatus(demo.status.name())
                        .detail(demo.status == TaskStatus.DONE ? "验收通过，任务完成" : null)
                        .createdAt(demo.createdAt.plusDays(1).plusHours(2))
                        .build());
            }
        }

        Task first = taskRepository.findAll().stream()
                .filter(task -> "Q4 品牌发布会视觉方案".equals(task.getTitle()))
                .findFirst().orElse(null);
        if (first != null) {
            saveComment(first, manager, "主视觉方向已确认，邀请函可以同步推进。", now.minusDays(3));
            saveComment(first, lina, "收到，今天下班前提交第二版邀请函。", now.minusDays(2));
            saveComment(first, admin, "物料预算记得同步财务，避免临近活动卡审批。", now.minusHours(8));
        }
        Task second = taskRepository.findAll().stream()
                .filter(task -> "客户数据看板 2.0 指标梳理".equals(task.getTitle()))
                .findFirst().orElse(null);
        if (second != null) {
            saveComment(second, manager, "留存口径需要区分新老用户，评审时展开说明。", now.minusDays(1));
            saveComment(second, wangqiang, "指标字典已更新到最新版本，请查收。", now.minusHours(4));
        }
        Task third = taskRepository.findAll().stream()
                .filter(task -> "支付模块接口联调".equals(task.getTitle()))
                .findFirst().orElse(null);
        if (third != null) {
            saveComment(third, wangqiang, "微信侧回调已打通，支付宝沙箱环境等待对方配置。", now.minusHours(6));
            saveComment(third, manager, "已跟进支付渠道，预计明天可用，今天先补充异常用例。", now.minusHours(3));
        }

        if (first != null) {
            seedFile(first, lina, "Q4品牌发布会视觉需求说明.md", "text/markdown",
                    """
                    # Q4 品牌发布会视觉需求说明

                    ## 目标
                    - 统一主视觉、邀请函与现场物料的设计语言
                    - 强化品牌在专业与温度之间的平衡

                    ## 交付清单
                    1. 主视觉 KV（横版 / 竖版）
                    2. 电子邀请函
                    3. 现场签到背板与导视

                    ## 时间节点
                    - 12 月 8 日：第二版方案评审
                    - 12 月 12 日：全部物料定稿
                    """, now.minusDays(2));
        }
        if (second != null) {
            seedFile(second, wangqiang, "数据看板指标字典 v2.csv", "text/csv",
                    """
                    指标编码,指标名称,口径说明,负责人
                    DAU,日活跃用户,当日登录去重用户数,王强
                    RETENTION_7D,7日留存,新增用户第7日仍活跃占比,王强
                    CONVERSION,转化率,完成关键行为用户/访问用户,陈曦
                    """, now.minusHours(5));
        }
    }

    private void seedFile(Task task, User uploader, String originalName, String contentType,
                          String content, LocalDateTime createdAt) {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        String extension = originalName.substring(originalName.lastIndexOf('.') + 1).toLowerCase();
        StorageService.StoredObject stored = storageService.store(bytes, extension);
        StoredFile file = StoredFile.builder()
                .originalName(originalName)
                .storedKey(stored.key())
                .contentType(contentType)
                .sizeBytes((long) bytes.length)
                .storageType(storageService.type())
                .task(task)
                .uploader(uploader)
                .createdAt(createdAt)
                .build();
        storedFileRepository.save(file);
        activityRepository.save(TaskActivity.builder()
                .taskId(task.getId())
                .operator(uploader)
                .action("FILE_UPLOADED")
                .detail("上传了文件 " + originalName)
                .createdAt(createdAt.plusSeconds(3))
                .build());
    }

    private void saveComment(Task task, User user, String content, LocalDateTime createdAt) {
        TaskComment comment = TaskComment.builder()
                .taskId(task.getId())
                .user(user)
                .content(content)
                .createdAt(createdAt)
                .build();
        commentRepository.save(comment);
        activityRepository.save(TaskActivity.builder()
                .taskId(task.getId())
                .operator(user)
                .action("COMMENTED")
                .detail(content)
                .createdAt(createdAt.plusSeconds(2))
                .build());
    }

    private void seedDemoLogs(User admin, User manager, User lina, User wangqiang) {
        LocalDateTime now = LocalDateTime.now();
        List<OperationLog> logs = List.of(
                demoLog(admin, "认证", "用户登录", "POST", "/api/auth/login", "127.0.0.1", now.minusHours(9), 86, 200, true),
                demoLog(manager, "任务管理", "创建任务", "POST", "/api/tasks", "10.0.0.18", now.minusHours(7), 142, 200, true),
                demoLog(manager, "任务管理", "流转任务状态", "POST", "/api/tasks/2/transition", "10.0.0.18", now.minusHours(5), 95, 200, true),
                demoLog(wangqiang, "任务协作", "发表评论", "POST", "/api/tasks/2/comments", "10.0.0.26", now.minusHours(4), 64, 200, true),
                demoLog(lina, "文件中心", "上传文件", "POST", "/api/files", "10.0.0.31", now.minusHours(3), 328, 200, true),
                demoLog(admin, "成员管理", "编辑成员", "PUT", "/api/users/3", "127.0.0.1", now.minusHours(2), 118, 200, true)
        );
        operationLogRepository.saveAll(logs);
    }

    private OperationLog demoLog(User user, String module, String action, String method, String uri,
                                 String ip, LocalDateTime createdAt, long duration, int status, boolean success) {
        return OperationLog.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .module(module)
                .action(action)
                .requestMethod(method)
                .requestUri(uri)
                .requestParams("{\"demo\":true}")
                .ip(ip)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/131.0")
                .httpStatus(status)
                .success(success)
                .durationMs(duration)
                .createdAt(createdAt)
                .build();
    }

    private record DemoTask(String title, String description, TaskStatus status, TaskPriority priority,
                            int progress, User assignee, User creator, LocalDateTime dueDate,
                            LocalDateTime completedAt, LocalDateTime createdAt) {
    }
}
