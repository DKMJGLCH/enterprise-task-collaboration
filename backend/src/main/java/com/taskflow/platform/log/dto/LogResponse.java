package com.taskflow.platform.log.dto;

import com.taskflow.platform.log.entity.OperationLog;

import java.time.LocalDateTime;

public record LogResponse(
        Long id,
        Long userId,
        String username,
        String module,
        String action,
        String requestMethod,
        String requestUri,
        String requestParams,
        String ip,
        String userAgent,
        Integer httpStatus,
        Boolean success,
        String errorMessage,
        Long durationMs,
        LocalDateTime createdAt
) {
    public static LogResponse from(OperationLog log) {
        return new LogResponse(
                log.getId(),
                log.getUserId(),
                log.getUsername(),
                log.getModule(),
                log.getAction(),
                log.getRequestMethod(),
                log.getRequestUri(),
                log.getRequestParams(),
                log.getIp(),
                log.getUserAgent(),
                log.getHttpStatus(),
                log.getSuccess(),
                log.getErrorMessage(),
                log.getDurationMs(),
                log.getCreatedAt()
        );
    }
}
