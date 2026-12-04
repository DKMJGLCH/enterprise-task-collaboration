package com.taskflow.platform.dashboard.controller;

import com.taskflow.platform.common.ApiResponse;
import com.taskflow.platform.dashboard.dto.DashboardResponse;
import com.taskflow.platform.dashboard.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping
    @PreAuthorize("hasAuthority('DASHBOARD_VIEW')")
    public ApiResponse<DashboardResponse> dashboard(
            @RequestParam(defaultValue = "false") boolean refresh) {
        return ApiResponse.success(dashboardService.getDashboard(refresh));
    }
}
