package com.taskflow.platform.task.dto;

import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@Getter
@Setter
public class TaskQuery {

    private int page = 1;
    private int size = 10;
    private String keyword;
    private String status;
    private String priority;
    private Long assigneeId;
    private Long creatorId;
    private String view = "all";

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dueDateFrom;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dueDateTo;

    private Boolean overdue;

    public int safePage() {
        return Math.max(1, page);
    }

    public int safeSize() {
        return Math.min(100, Math.max(1, size));
    }
}
