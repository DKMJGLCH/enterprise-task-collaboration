package com.taskflow.platform.log.controller;

import com.taskflow.platform.common.ApiResponse;
import com.taskflow.platform.common.PageResult;
import com.taskflow.platform.log.dto.LogQuery;
import com.taskflow.platform.log.dto.LogResponse;
import com.taskflow.platform.log.service.OperationLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/logs")
@RequiredArgsConstructor
public class OperationLogController {

    private final OperationLogService operationLogService;

    @GetMapping
    @PreAuthorize("hasAuthority('LOG_VIEW')")
    public ApiResponse<PageResult<LogResponse>> query(LogQuery query) {
        return ApiResponse.success(operationLogService.query(query));
    }

    @GetMapping("/modules")
    @PreAuthorize("hasAuthority('LOG_VIEW')")
    public ApiResponse<List<String>> modules() {
        return ApiResponse.success(operationLogService.modules());
    }
}
