package com.taskflow.platform.log.dto;

import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@Getter
@Setter
public class LogQuery {

    private int page = 1;
    private int size = 10;
    private String keyword;
    private String module;
    private Boolean success;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    public int safePage() {
        return Math.max(1, page);
    }

    public int safeSize() {
        return Math.min(100, Math.max(1, size));
    }
}
