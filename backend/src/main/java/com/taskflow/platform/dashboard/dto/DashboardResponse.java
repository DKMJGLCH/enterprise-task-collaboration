package com.taskflow.platform.dashboard.dto;

import com.taskflow.platform.task.dto.TaskResponse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record DashboardResponse(
        Overview overview,
        List<TrendPoint> trend,
        List<DistributionItem> statusDistribution,
        List<DistributionItem> priorityDistribution,
        List<WorkloadItem> workload,
        List<TaskResponse> recentTasks,
        List<TaskResponse> myTasks,
        LocalDateTime generatedAt
) {

    public record Overview(
            long totalTasks,
            long inProgressTasks,
            long completedTasks,
            long overdueTasks,
            double completionRate,
            long teamMembers
    ) {
    }

    public record TrendPoint(
            LocalDate date,
            String label,
            long created,
            long completed
    ) {
    }

    public record DistributionItem(
            String code,
            String label,
            long value
    ) {
    }

    public record WorkloadItem(
            Long userId,
            String name,
            String avatar,
            long total,
            long completed,
            long pending
    ) {
    }
}
