package com.taskflow.platform.dashboard.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.platform.common.enums.TaskPriority;
import com.taskflow.platform.common.enums.TaskStatus;
import com.taskflow.platform.dashboard.dto.DashboardResponse;
import com.taskflow.platform.security.SecurityUtils;
import com.taskflow.platform.security.UserPrincipal;
import com.taskflow.platform.task.dto.TaskResponse;
import com.taskflow.platform.task.entity.Task;
import com.taskflow.platform.task.repository.TaskRepository;
import com.taskflow.platform.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    private static final Duration CACHE_TTL = Duration.ofSeconds(45);
    private static final int TREND_DAYS = 14;
    private static final String CACHE_PREFIX = "dashboard:v1:user:";

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public DashboardResponse getDashboard(boolean refresh) {
        UserPrincipal principal = SecurityUtils.requireUser();
        String cacheKey = CACHE_PREFIX + principal.getId();
        if (!refresh) {
            DashboardResponse cached = readCache(cacheKey);
            if (cached != null) {
                return cached;
            }
        }

        Long scopeUserId = principal.isAdminOrManager() ? null : principal.getId();
        Map<TaskStatus, Long> statusCounts = loadStatusCounts(scopeUserId);
        long total = statusCounts.values().stream().mapToLong(Long::longValue).sum();
        long inProgress = statusCounts.getOrDefault(TaskStatus.IN_PROGRESS, 0L);
        long completed = statusCounts.getOrDefault(TaskStatus.DONE, 0L);
        long overdue = taskRepository.countOverdueForScope(LocalDateTime.now(), scopeUserId);
        double completionRate = total == 0 ? 0 : Math.round(completed * 1000.0 / total) / 10.0;
        long teamMembers = userRepository.countByStatus(1);

        DashboardResponse response = new DashboardResponse(
                new DashboardResponse.Overview(total, inProgress, completed, overdue, completionRate, teamMembers),
                buildTrend(scopeUserId),
                buildStatusDistribution(statusCounts),
                buildPriorityDistribution(loadPriorityCounts(scopeUserId)),
                buildWorkload(principal),
                recentTasks(principal),
                myOpenTasks(principal.getId()),
                LocalDateTime.now()
        );
        writeCache(cacheKey, response);
        return response;
    }

    private Map<TaskStatus, Long> loadStatusCounts(Long scopeUserId) {
        Map<TaskStatus, Long> counts = new EnumMap<>(TaskStatus.class);
        for (TaskStatus status : TaskStatus.values()) {
            counts.put(status, 0L);
        }
        for (Object[] row : taskRepository.countByStatusForScope(scopeUserId)) {
            try {
                counts.put(TaskStatus.valueOf(String.valueOf(row[0])), ((Number) row[1]).longValue());
            } catch (IllegalArgumentException ex) {
                log.warn("Unknown task status in dashboard aggregation: {}", row[0]);
            }
        }
        return counts;
    }

    private Map<TaskPriority, Long> loadPriorityCounts(Long scopeUserId) {
        Map<TaskPriority, Long> counts = new EnumMap<>(TaskPriority.class);
        for (TaskPriority priority : TaskPriority.values()) {
            counts.put(priority, 0L);
        }
        for (Object[] row : taskRepository.countByPriorityForScope(scopeUserId)) {
            try {
                counts.put(TaskPriority.valueOf(String.valueOf(row[0])), ((Number) row[1]).longValue());
            } catch (IllegalArgumentException ex) {
                log.warn("Unknown task priority in dashboard aggregation: {}", row[0]);
            }
        }
        return counts;
    }

    private List<DashboardResponse.TrendPoint> buildTrend(Long scopeUserId) {
        LocalDate start = LocalDate.now().minusDays(TREND_DAYS - 1L);
        LocalDateTime startTime = start.atStartOfDay();
        Map<LocalDate, Long> created = toDateCountMap(taskRepository.countCreatedTrend(startTime, scopeUserId));
        Map<LocalDate, Long> completed = toDateCountMap(taskRepository.countCompletedTrend(startTime, scopeUserId));
        List<DashboardResponse.TrendPoint> points = new ArrayList<>();
        for (int i = 0; i < TREND_DAYS; i++) {
            LocalDate date = start.plusDays(i);
            points.add(new DashboardResponse.TrendPoint(
                    date,
                    String.format("%02d-%02d", date.getMonthValue(), date.getDayOfMonth()),
                    created.getOrDefault(date, 0L),
                    completed.getOrDefault(date, 0L)
            ));
        }
        return points;
    }

    private Map<LocalDate, Long> toDateCountMap(List<Object[]> rows) {
        Map<LocalDate, Long> map = new LinkedHashMap<>();
        for (Object[] row : rows) {
            map.merge(toLocalDate(row[0]), ((Number) row[1]).longValue(), Long::sum);
        }
        return map;
    }

    private LocalDate toLocalDate(Object value) {
        if (value instanceof LocalDate localDate) {
            return localDate;
        }
        if (value instanceof java.sql.Date sqlDate) {
            return sqlDate.toLocalDate();
        }
        return LocalDate.parse(String.valueOf(value));
    }

    private List<DashboardResponse.DistributionItem> buildStatusDistribution(Map<TaskStatus, Long> counts) {
        return java.util.Arrays.stream(TaskStatus.values())
                .map(status -> new DashboardResponse.DistributionItem(
                        status.name(), status.getLabel(), counts.getOrDefault(status, 0L)))
                .toList();
    }

    private List<DashboardResponse.DistributionItem> buildPriorityDistribution(Map<TaskPriority, Long> counts) {
        return java.util.Arrays.stream(TaskPriority.values())
                .map(priority -> new DashboardResponse.DistributionItem(
                        priority.name(), priority.getLabel(), counts.getOrDefault(priority, 0L)))
                .toList();
    }

    private List<DashboardResponse.WorkloadItem> buildWorkload(UserPrincipal principal) {
        List<Object[]> rows = principal.isAdminOrManager()
                ? taskRepository.workloadByAssignee()
                : taskRepository.workloadForUser(principal.getId());
        List<DashboardResponse.WorkloadItem> items = new ArrayList<>();
        for (Object[] row : rows) {
            long total = ((Number) row[3]).longValue();
            if (total == 0 && principal.isAdminOrManager()) {
                continue;
            }
            items.add(new DashboardResponse.WorkloadItem(
                    ((Number) row[0]).longValue(),
                    String.valueOf(row[1]),
                    row[2] == null ? null : String.valueOf(row[2]),
                    total,
                    ((Number) row[4]).longValue(),
                    ((Number) row[5]).longValue()
            ));
            if (items.size() >= 6) {
                break;
            }
        }
        return items;
    }

    private List<TaskResponse> recentTasks(UserPrincipal principal) {
        Specification<Task> specification = scopeSpecification(principal);
        PageRequest pageable = PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "updatedAt"));
        return taskRepository.findAll(specification, pageable).getContent().stream()
                .map(TaskResponse::from)
                .toList();
    }

    private List<TaskResponse> myOpenTasks(Long userId) {
        Specification<Task> specification = (root, query, cb) -> cb.and(
                cb.isFalse(root.get("deleted")),
                cb.equal(root.get("assignee").get("id"), userId),
                root.get("status").in(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.IN_REVIEW)
        );
        PageRequest pageable = PageRequest.of(0, 5, Sort.by(Sort.Direction.ASC, "dueDate"));
        return taskRepository.findAll(specification, pageable).getContent().stream()
                .map(TaskResponse::from)
                .toList();
    }

    private Specification<Task> scopeSpecification(UserPrincipal principal) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isFalse(root.get("deleted")));
            if (!principal.isAdminOrManager()) {
                predicates.add(cb.or(
                        cb.equal(root.get("creator").get("id"), principal.getId()),
                        cb.equal(root.get("assignee").get("id"), principal.getId())
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private DashboardResponse readCache(String key) {
        try {
            String json = redisTemplate.opsForValue().get(key);
            if (json == null) {
                return null;
            }
            return objectMapper.readValue(json, DashboardResponse.class);
        } catch (Exception ex) {
            log.debug("Dashboard cache read skipped: {}", ex.getMessage());
            return null;
        }
    }

    private void writeCache(String key, DashboardResponse response) {
        try {
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(response), CACHE_TTL);
        } catch (Exception ex) {
            log.debug("Dashboard cache write skipped: {}", ex.getMessage());
        }
    }
}
