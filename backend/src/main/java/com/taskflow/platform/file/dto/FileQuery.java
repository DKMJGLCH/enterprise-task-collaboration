package com.taskflow.platform.file.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FileQuery {

    private int page = 1;
    private int size = 10;
    private String keyword;
    private Long taskId;

    public int safePage() {
        return Math.max(1, page);
    }

    public int safeSize() {
        return Math.min(100, Math.max(1, size));
    }
}
