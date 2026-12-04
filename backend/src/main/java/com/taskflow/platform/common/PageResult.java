package com.taskflow.platform.common;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * 统一分页响应。page 从 1 开始，与前端分页组件保持一致。
 */
public record PageResult<T>(
        List<T> items,
        long total,
        int page,
        int size,
        int totalPages
) {

    public static <T> PageResult<T> of(Page<T> page) {
        return new PageResult<>(
                page.getContent(),
                page.getTotalElements(),
                page.getNumber() + 1,
                page.getSize(),
                page.getTotalPages()
        );
    }

    public static <T> PageResult<T> of(List<T> items, long total, int page, int size) {
        int totalPages = size == 0 ? 0 : (int) Math.ceil((double) total / size);
        return new PageResult<>(items, total, page, size, totalPages);
    }
}
