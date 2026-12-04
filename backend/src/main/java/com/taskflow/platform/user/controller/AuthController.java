package com.taskflow.platform.user.controller;

import com.taskflow.platform.common.ApiResponse;
import com.taskflow.platform.log.aspect.LogOperation;
import com.taskflow.platform.user.dto.LoginRequest;
import com.taskflow.platform.user.dto.LoginResponse;
import com.taskflow.platform.user.dto.UserProfile;
import com.taskflow.platform.user.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request,
                                            HttpServletRequest httpRequest) {
        return ApiResponse.success(authService.login(request, httpRequest));
    }

    @GetMapping("/me")
    public ApiResponse<UserProfile> me() {
        return ApiResponse.success(authService.me());
    }

    @PostMapping("/logout")
    @LogOperation(module = "认证", action = "退出登录")
    public ApiResponse<Void> logout(HttpServletRequest request) {
        authService.logout(request);
        return ApiResponse.success();
    }
}
